package pt.marazul.cucumber.steps;

import io.cucumber.java.pt.Dado;
import io.cucumber.java.pt.Então;
import io.cucumber.java.pt.Quando;
import io.restassured.http.ContentType;
import io.restassured.path.json.JsonPath;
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
import pt.marazul.support.TripJourneys;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

public class HistorySteps {
    private static final Instant SCENARIO_START = LocalDateTime.of(2026, 12, 2, 8, 0)
            .atZone(ClockConfiguration.OPERATING_ZONE).toInstant();
    private static final Duration BETWEEN_TRIPS = Duration.ofMinutes(1);
    private static final Pattern DURATION = Pattern.compile("(\\d+) min (\\d+) s");
    private static final Map<String, String> STATUSES = Map.of("terminada", "FINISHED", "em curso", "IN_PROGRESS");

    private final ApiSteps api;
    private final ReturnSteps returns;
    private final MutableClock clock;
    private final TripJourneys journeys;
    private final Map<String, TripJourneys.GuestAccess> guests = new HashMap<>();

    public HistorySteps(ApiSteps api, ReturnSteps returns, MutableClock clock, FleetApi fleet,
                        ApplicationEventPublisher events, GuestDirectory directory, CodeHasher hasher,
                        ReservationRepository reservations, VehicleRepository vehicles, LocationService locations,
                        SegmentService segments) {
        this.api = api;
        this.returns = returns;
        this.clock = clock;
        this.journeys = new TripJourneys(directory, hasher, fleet, events, clock, reservations, vehicles, locations,
                segments);
    }

    @Dado("que a/o {word} fez estas viagens a partir do hub {string}, pela ordem da tabela:")
    public void fezEstasViagens(String name, String hubName, List<Map<String, String>> trips) {
        String hub = returns.hubCode(hubName);
        Instant start = SCENARIO_START;
        clock.set(start);
        TripJourneys.GuestAccess guest = journeys.guest(name);
        for (Map<String, String> trip : trips) {
            clock.set(start);
            guest = journeys.signInAgain(guest);
            VehicleView bike = journeys.bikeAt(hub);
            UUID reservationId = journeys.reservationOf(guest, bike);
            Response unlocked = journeys.unlock(guest.token(), reservationId, null);
            assertThat(unlocked.statusCode()).as(unlocked.asPrettyString()).isEqualTo(201);

            Instant end = start.plus(duration(trip.get("duração")));
            clock.set(end);
            guest = journeys.signInAgain(guest);
            if ("terminada".equals(trip.get("estado"))) {
                Response returned = TripJourneys.withCsrf().header("Authorization", "Bearer " + guest.token())
                        .body("{\"hubCode\":\"" + hub + "\"}")
                        .post("/api/trips/{id}/return", unlocked.jsonPath().getString("id"));
                assertThat(returned.statusCode()).as(returned.asPrettyString()).isEqualTo(200);
            }
            start = end.plus(BETWEEN_TRIPS);
        }
        guests.put(name, guest);
    }

    @Dado("que a/o {word} e a/o {word} estão autenticados como hóspedes")
    public void estaoAutenticadosComoHospedes(String first, String second) {
        guests.put(first, journeys.guest(first));
        guests.put(second, journeys.guest(second));
    }

    @Quando("a/o {word} abre o seu histórico")
    public void abreOSeuHistorico(String name) {
        api.respondWith(asGuest(name).get("/api/trips?mine"));
    }

    @Quando("a/o {word} pede o histórico de viagens da/do {word}")
    public void pedeOHistoricoDeViagensDe(String name, String other) {
        api.respondWith(asGuest(name).get("/api/trips?guestId=" + guest(other).guestId()));
    }

    @Quando("a/o {word} pede o histórico de encargos da/do {word}")
    public void pedeOHistoricoDeEncargosDe(String name, String other) {
        api.respondWith(asGuest(name).get("/api/charges/" + guest(other).guestId()));
    }

    @Então("o histórico mostra, da viagem mais recente para a mais antiga:")
    public void oHistoricoMostra(List<Map<String, String>> expected) {
        JsonPath history = api.lastResponse().jsonPath();
        assertThat(history.getList("$")).hasSize(expected.size());
        for (int i = 0; i < expected.size(); i++) {
            Map<String, String> row = expected.get(i);
            String entry = "[" + i + "].";
            assertThat(history.getLong(entry + "durationSeconds")).as("duração da linha %d", i + 1)
                    .isEqualTo(duration(row.get("duração")).toSeconds());
            assertThat(history.getString(entry + "status")).as("estado da linha %d", i + 1)
                    .isEqualTo(STATUSES.get(row.get("estado")));
            assertThat(history.getLong(entry + "unlockFeeCents")).as("desbloqueio da linha %d", i + 1)
                    .isEqualTo(ReturnSteps.cents(row.get("desbloqueio")));
            assertThat(history.getLong(entry + "timeCents")).as("tempo da linha %d", i + 1)
                    .isEqualTo(ReturnSteps.cents(row.get("tempo")));
            assertThat(history.getLong(entry + "surchargeCents")).as("sobretaxa da linha %d", i + 1)
                    .isEqualTo(ReturnSteps.cents(row.get("sobretaxa")));
            assertThat(history.getLong(entry + "chargeCents")).as("total da linha %d", i + 1)
                    .isEqualTo(ReturnSteps.cents(row.get("total")));
        }
    }

    @Então("o histórico não destaca nenhum encargo pendente")
    public void naoDestacaNenhumEncargoPendente() {
        List<Long> pending = api.lastResponse().jsonPath().getList("pendingCents", Long.class);
        assertThat(pending).isNotEmpty().allMatch(cents -> cents == 0);
    }

    @Então("a viagem de {int} min {int} s tem o encargo total de {string}")
    public void aViagemTemOEncargoTotalDe(int minutes, int seconds, String amount) {
        assertThat(tripLasting(minutes, seconds).get("chargeCents"))
                .isEqualTo((int) ReturnSteps.cents(amount));
    }

    @Então("o histórico destaca a viagem de {int} min {int} s com {string} em falta")
    public void destacaAViagemComEmFalta(int minutes, int seconds, String amount) {
        assertThat(tripLasting(minutes, seconds).get("pendingCents"))
                .isEqualTo((int) ReturnSteps.cents(amount));
    }

    private Map<String, Object> tripLasting(int minutes, int seconds) {
        long durationSeconds = Duration.ofMinutes(minutes).plusSeconds(seconds).toSeconds();
        List<Map<String, Object>> trips = api.lastResponse().jsonPath().getList("$");
        return trips.stream()
                .filter(trip -> ((Number) trip.get("durationSeconds")).longValue() == durationSeconds)
                .findFirst()
                .orElseThrow(() -> new AssertionError("Não há nenhuma viagem de " + minutes + " min " + seconds + " s"));
    }

    private io.restassured.specification.RequestSpecification asGuest(String name) {
        return given().header("Authorization", "Bearer " + guest(name).token()).accept(ContentType.JSON);
    }

    private TripJourneys.GuestAccess guest(String name) {
        TripJourneys.GuestAccess guest = guests.get(name);
        assertThat(guest).as("o cenário não autenticou " + name).isNotNull();
        return guest;
    }

    private static Duration duration(String text) {
        Matcher matcher = DURATION.matcher(text.strip());
        assertThat(matcher.matches()).as("duração no formato «30 min 00 s»: " + text).isTrue();
        return Duration.ofMinutes(Long.parseLong(matcher.group(1))).plusSeconds(Long.parseLong(matcher.group(2)));
    }
}
