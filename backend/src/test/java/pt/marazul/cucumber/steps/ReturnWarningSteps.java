package pt.marazul.cucumber.steps;

import io.cucumber.java.pt.Dado;
import io.cucumber.java.pt.Então;
import io.cucumber.java.pt.Quando;
import io.restassured.http.ContentType;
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
import pt.marazul.telemetry.api.TelemetryReadingReceived;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

public class ReturnWarningSteps {
    private static final Duration WARNING_DEADLINE = Duration.ofSeconds(5);
    private static final Duration BETWEEN_READINGS = Duration.ofMinutes(1);
    /** Antes de a Marta entrar e longe da hora-limite das 18h00 (BR5): ida e volta ao Miradouro são 50 minutos. */
    private static final Instant SCENARIO_START = LocalDate.of(2026, 12, 1).atTime(10, 0)
            .atZone(ClockConfiguration.OPERATING_ZONE).toInstant();

    private final ApiSteps api;
    private final PeriodBookingSteps pedro;
    private final MutableClock clock;
    private final ApplicationEventPublisher events;
    private final TripJourneys journeys;
    private TripJourneys.Network network;
    private String vehicleCode;
    private String tripId;
    private String firstWarningIssuedAt;
    private boolean readingSent;

    public ReturnWarningSteps(ApiSteps api, PeriodBookingSteps pedro, MutableClock clock, ApplicationEventPublisher events,
                              GuestDirectory directory, CodeHasher hasher, FleetApi fleet, ReservationRepository reservations,
                              VehicleRepository vehicles, LocationService locations, SegmentService segments) {
        this.api = api;
        this.pedro = pedro;
        this.clock = clock;
        this.events = events;
        this.journeys = new TripJourneys(directory, hasher, fleet, events, clock, reservations, vehicles, locations, segments);
    }

    @Dado("que a rede tem o Hotel Alvina Mar, a Praia da Ribeira e o Miradouro da Costa Norte com os seus troços")
    public void aRedeTemOsLocaisEOsTrocos() {
        clock.set(SCENARIO_START);
        network = journeys.registerNetwork();
    }

    @Dado("^uma viagem da Marta do Hotel Alvina Mar para (?:o|a) (.+)$")
    public void umaViagemDaMarta(String destination) {
        Map<String, String> codes = Map.of("Miradouro da Costa Norte", network.viewpoint(), "Praia da Ribeira", network.beach());
        startTrip(codes.get(destination));
    }

    @Dado("uma viagem da Marta do Hotel Alvina Mar sem destino")
    public void umaViagemDaMartaSemDestino() {
        startTrip(null);
    }

    private void startTrip(String destinationCode) {
        TripJourneys.GuestAccess marta = new TripJourneys.GuestAccess(martaGuestId(), api.guestToken());
        VehicleView bike = journeys.bikeAt(network.hub());
        Response created = journeys.unlock(marta.token(), journeys.reservationOf(marta, bike), destinationCode);
        assertThat(created.statusCode()).as(created.asPrettyString()).isEqualTo(201);
        vehicleCode = bike.code();
        tripId = created.jsonPath().getString("id");
    }

    @Quando("^a bicicleta (?:enviou|envia) uma leitura de (\\d+) % de bateria$")
    public void aBicicletaEnviaUmaLeitura(int battery) {
        if (readingSent) {
            clock.set(clock.instant().plus(BETWEEN_READINGS));
        }
        events.publishEvent(new TelemetryReadingReceived(vehicleCode, clock.instant(), battery, false, null, false));
        readingSent = true;
        if (firstWarningIssuedAt == null) {
            firstWarningIssuedAt = martaTrip().jsonPath().getString("returnWarning.issuedAt");
        }
    }

    @Quando("a bicicleta trancada envia uma leitura de {int} % de bateria")
    public void aBicicletaTrancadaEnviaUmaLeitura(int battery) {
        events.publishEvent(new TelemetryReadingReceived(vehicleCode, clock.instant(), battery, true, null, false));
    }

    @Quando("o Pedro consulta a viagem da Marta")
    public void oPedroConsultaAViagemDaMarta() {
        api.respondWith(journeys.trip(pedro.pedroToken(), tripId));
    }

    @Então("o aviso de carga aparece em menos de 5 segundos")
    public void oAvisoApareceEmMenosDe5Segundos() {
        await().atMost(WARNING_DEADLINE).untilAsserted(
                () -> assertThat(martaTrip().jsonPath().getMap("returnWarning")).isNotNull());
    }

    @Então("a carga exigida para o regresso é de {} %")
    public void aCargaExigidaE(String percentage) {
        BigDecimal expected = new BigDecimal(percentage.replace(',', '.'));
        assertThat(new BigDecimal(martaTrip().jsonPath().getString("returnRequiredPercentage")))
                .isEqualByComparingTo(expected);
    }

    @Então("a viagem não tem aviso de carga")
    public void aViagemNaoTemAviso() {
        assertThat(martaTrip().jsonPath().getMap("returnWarning")).isNull();
    }

    @Então("a viagem tem um só aviso de carga, o da leitura de {int} %")
    public void aViagemTemUmSoAviso(int battery) {
        var warning = martaTrip().jsonPath();
        assertThat(warning.getInt("returnWarning.batteryPercentage")).isEqualTo(battery);
        assertThat(warning.getString("returnWarning.issuedAt")).isNotNull().isEqualTo(firstWarningIssuedAt);
    }

    private Response martaTrip() {
        return journeys.trip(api.guestToken(), tripId);
    }

    private UUID martaGuestId() {
        String guestId = given().accept(ContentType.JSON).header("Authorization", "Bearer " + api.guestToken())
                .get("/api/auth/guest/session").jsonPath().getString("guestId");
        return UUID.fromString(guestId);
    }
}
