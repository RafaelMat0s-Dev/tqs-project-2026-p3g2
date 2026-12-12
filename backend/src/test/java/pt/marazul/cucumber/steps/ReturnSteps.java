package pt.marazul.cucumber.steps;

import io.cucumber.java.pt.Dado;
import io.cucumber.java.pt.Então;
import io.cucumber.java.pt.Quando;
import io.restassured.response.Response;
import org.springframework.context.ApplicationEventPublisher;
import pt.marazul.booking.application.ReservationRepository;
import pt.marazul.booking.application.VehicleRepository;
import pt.marazul.cucumber.MutableClock;
import pt.marazul.fleet.api.FleetApi;
import pt.marazul.fleet.api.VehicleView;
import pt.marazul.identity.application.CodeHasher;
import pt.marazul.identity.application.GuestDirectory;
import pt.marazul.network.application.LocationService;
import pt.marazul.network.application.SegmentService;
import pt.marazul.shared.infrastructure.ClockConfiguration;
import pt.marazul.support.ReturnNetwork;
import pt.marazul.support.TripJourneys;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

public class ReturnSteps {
    private static final Instant SCENARIO_START = LocalDateTime.of(2026, 12, 2, 10, 0)
            .atZone(ClockConfiguration.OPERATING_ZONE).toInstant();
    private static final Map<String, VehicleView.Status> STATES = Map.of(
            "Disponível", VehicleView.Status.AVAILABLE, "Em uso", VehicleView.Status.IN_USE,
            "Manutenção", VehicleView.Status.MAINTENANCE);

    private final ApiSteps api;
    private final MutableClock clock;
    private final FleetApi fleet;
    private final TripJourneys journeys;
    private final ReturnNetwork network;
    private final Map<String, String> hubsByName = new HashMap<>();
    private final Map<String, Traveller> travellers = new HashMap<>();
    private final List<Response> simultaneous = new ArrayList<>();

    public record Traveller(TripJourneys.GuestAccess guest, String tripId, UUID vehicleId, UUID reservationId) { }

    public ReturnSteps(ApiSteps api, MutableClock clock, FleetApi fleet, ApplicationEventPublisher events,
                       GuestDirectory directory, CodeHasher hasher, ReservationRepository reservations,
                       VehicleRepository vehicles, LocationService locations, SegmentService segments) {
        this.api = api;
        this.clock = clock;
        this.fleet = fleet;
        this.journeys = new TripJourneys(directory, hasher, fleet, events, clock, reservations, vehicles, locations,
                segments);
        this.network = new ReturnNetwork(locations, fleet);
    }

    @Dado("que o hub {string} tem {int} docas e {int} bicicletas")
    public void eUmHubComDocasEBicicletas(String name, int docks, int bikes) {
        hubsByName.put(name, network.hub(name, docks, bikes));
    }

    @Dado("que o hub {string} tem {int} docas e {int} bicicletas e fica a {int} m do hub {string}")
    public void eUmHubAMetrosDe(String name, int docks, int bikes, int meters, String reference) {
        assertThat(hubsByName).containsKey(reference);
        hubsByName.put(name, network.hubNorthOf(name, docks, bikes, meters));
    }

    @Dado("que o único outro hub com docas livres fica a {int} m do hub {string}")
    public void oUnicoOutroHubFicaA(int meters, String reference) {
        assertThat(hubsByName).containsKey(reference);
        hubsByName.put("Hub do Farol", network.hubNorthOf("Hub do Farol", 12, 0, meters));
    }

    @Dado("que a/o {word} está em viagem há {int} min {int} s")
    public void estaEmViagemHa(String name, int minutes, int seconds) {
        startTrips(List.of(name), Duration.ofMinutes(minutes).plusSeconds(seconds));
    }

    @Dado("que a/o {word} e a/o {word} estão em viagem há {int} min {int} s")
    public void estaoEmViagemHa(String first, String second, int minutes, int seconds) {
        startTrips(List.of(first, second), Duration.ofMinutes(minutes).plusSeconds(seconds));
    }

    @Quando("a/o {word} devolve a bicicleta no hub {string}")
    public void devolveABicicletaNoHub(String name, String hubName) {
        api.respondWith(giveBack(travellers.get(name), hub(hubName)));
    }

    @Quando("um visitante sem sessão devolve a bicicleta da/do {word} no hub {string}")
    public void umVisitanteSemSessaoDevolve(String name, String hubName) {
        api.respondWith(TripJourneys.withCsrf()
                .body("{\"hubCode\":\"" + hub(hubName) + "\"}")
                .post("/api/trips/{id}/return", travellers.get(name).tripId()));
    }

    @Quando("a/o {word} e a/o {word} devolvem as bicicletas no hub {string} ao mesmo tempo")
    public void devolvemAoMesmoTempo(String first, String second, String hubName) throws Exception {
        String hub = hub(hubName);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<Response>> pending = new ArrayList<>();
        try {
            for (String name : List.of(first, second)) {
                Traveller traveller = travellers.get(name);
                pending.add(pool.submit(() -> {
                    ready.countDown();
                    go.await();
                    return giveBack(traveller, hub);
                }));
            }
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            go.countDown();
            for (Future<Response> response : pending) {
                simultaneous.add(response.get(30, TimeUnit.SECONDS));
            }
        } finally {
            pool.shutdownNow();
        }
    }

    @Então("a viagem termina com o encargo de {string}")
    public void aViagemTerminaComOEncargoDe(String amount) {
        assertThat(api.lastResponse().jsonPath().getLong("chargeCents")).isEqualTo(cents(amount));
        assertThat(api.lastResponse().jsonPath().getString("endedAt")).isNotBlank();
    }

    @Então("a bicicleta da/do {word} fica {string} no hub {string}")
    public void aBicicletaFicaNoHub(String name, String state, String hubName) {
        VehicleView bike = fleet.findById(travellers.get(name).vehicleId()).orElseThrow();
        assertThat(bike.status()).isEqualTo(STATES.get(state));
        assertThat(bike.baseHubCode()).isEqualTo(hub(hubName));
    }

    @Então("é proposto o hub {string} a {int} m")
    public void ePropostoOHubA(String hubName, int meters) {
        assertThat(api.lastResponse().jsonPath().getString("alternativeHubName")).isEqualTo(hubName);
        assertThat(api.lastResponse().jsonPath().getString("alternativeHubCode")).isEqualTo(hub(hubName));
        assertThat(api.lastResponse().jsonPath().getLong("alternativeHubDistanceMeters")).isEqualTo(meters);
    }

    @Então("não é proposto nenhum hub")
    public void naoEPropostoNenhumHub() {
        assertThat(api.lastResponse().jsonPath().getString("alternativeHubCode")).isNull();
    }

    @Então("é indicado o contacto do operador {string}")
    public void eIndicadoOContactoDoOperador(String contact) {
        assertThat(api.lastResponse().jsonPath().getString("operatorContact")).isEqualTo(contact);
        assertThat(api.lastResponse().jsonPath().getString("detail")).contains(contact);
    }

    @Então("a viagem da/do {word} continua em curso")
    public void aViagemContinuaEmCurso(String name) {
        Traveller traveller = travellers.get(name);
        assertThat(journeys.trip(traveller.guest().token(), traveller.tripId()).jsonPath().getMap("tripReturn")).isNull();
        assertThat(fleet.findById(traveller.vehicleId()).orElseThrow().status()).isEqualTo(VehicleView.Status.IN_USE);
    }

    @Então("uma das devoluções é aceite")
    public void umaDasDevolucoesEAceite() {
        assertThat(simultaneous).extracting(Response::statusCode).containsOnlyOnce(200);
    }

    @Então("a outra é recusada com a regra {string}")
    public void aOutraERecusadaComARegra(String rule) {
        Response refused = simultaneous.stream().filter(response -> response.statusCode() != 200).findFirst()
                .orElseThrow();
        assertThat(refused.statusCode()).as(refused.asPrettyString()).isEqualTo(422);
        assertThat(refused.jsonPath().getString("rule")).isEqualTo(rule);
    }

    @Então("o hub {string} fica com as {int} docas ocupadas")
    public void oHubFicaComAsDocasOcupadas(String hubName, int docks) {
        assertThat(fleet.list(Optional.of(VehicleView.Status.AVAILABLE), Optional.of(hub(hubName))))
                .hasSize(docks);
    }

    private void startTrips(List<String> names, Duration elapsed) {
        clock.set(SCENARIO_START);
        String origin = network.hubNorthOf("Hub de partida", 20, 0, 5000);
        for (String name : names) {
            TripJourneys.GuestAccess guest = journeys.guest(name);
            VehicleView bike = journeys.bikeAt(origin);
            UUID reservationId = journeys.reservationOf(guest, bike);
            Response unlocked = journeys.unlock(guest.token(), reservationId, null);
            assertThat(unlocked.statusCode()).as(unlocked.asPrettyString()).isEqualTo(201);
            travellers.put(name, new Traveller(guest, unlocked.jsonPath().getString("id"), bike.id(), reservationId));
        }
        clock.set(SCENARIO_START.plus(elapsed));
        travellers.replaceAll((name, traveller) -> new Traveller(journeys.signInAgain(traveller.guest()),
                traveller.tripId(), traveller.vehicleId(), traveller.reservationId()));
    }

    private Response giveBack(Traveller traveller, String hubCode) {
        return TripJourneys.withCsrf().header("Authorization", "Bearer " + traveller.guest().token())
                .body("{\"hubCode\":\"" + hubCode + "\"}")
                .post("/api/trips/{id}/return", traveller.tripId());
    }

    public Traveller traveller(String name) {
        Traveller traveller = travellers.get(name);
        assertThat(traveller).as("o cenário não pôs " + name + " em viagem").isNotNull();
        return traveller;
    }

    static long cents(String amount) {
        String digits = amount.replace("€", "").replace(" ", "").replace(" ", "").strip();
        String[] parts = digits.split(",");
        return Long.parseLong(parts[0]) * 100 + (parts.length > 1 ? Long.parseLong(parts[1]) : 0);
    }

    public String hubCode(String name) {
        return hub(name);
    }

    private String hub(String name) {
        String code = hubsByName.get(name);
        assertThat(code).as("o cenário não registou o hub " + name).isNotNull();
        return code;
    }
}
