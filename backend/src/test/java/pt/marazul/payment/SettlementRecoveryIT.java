package pt.marazul.payment;

import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import pt.marazul.cucumber.MutableClock;
import pt.marazul.fleet.api.FleetApi;
import pt.marazul.fleet.api.VehicleView;
import pt.marazul.network.application.LocationService;
import pt.marazul.shared.infrastructure.ClockConfiguration;
import pt.marazul.support.RecordingPaymentGateway;
import pt.marazul.support.ReturnNetwork;
import pt.marazul.support.TestcontainersConfiguration;
import pt.marazul.support.TripJourneys;
import pt.marazul.support.TripJourneys.GuestAccess;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "marazul.trip.expiry-interval=1h",
        "marazul.payment.settlement.retry-interval=200ms",
        "marazul.payment.settlement.retry-delay=1m",
        "marazul.payment.settlement.max-attempts=3"})
@Import({TestcontainersConfiguration.class, TripJourneys.Configuration.class, RecordingPaymentGateway.Configuration.class,
        SettlementRecoveryIT.TestClock.class})
class SettlementRecoveryIT {
    private static final Instant T0 = Instant.parse("2026-12-09T09:00:00Z");

    @TestConfiguration(proxyBeanMethods = false)
    static class TestClock {
        @Bean
        @Primary
        MutableClock recoveryTestClock() {
            return new MutableClock(T0, ClockConfiguration.OPERATING_ZONE);
        }
    }

    @LocalServerPort
    int port;

    @Autowired
    TripJourneys journeys;

    @Autowired
    MutableClock clock;

    @Autowired
    LocationService locations;

    @Autowired
    FleetApi fleet;

    @Autowired
    RecordingPaymentGateway payments;

    @Autowired
    JdbcTemplate jdbc;

    private ReturnNetwork network;

    @BeforeEach
    void setUp() {
        RestAssured.port = port;
        clock.set(T0);
        network = new ReturnNetwork(locations, fleet);
    }

    @AfterEach
    void gatewayBackUp() {
        payments.unavailable(false);
    }

    private record Returned(GuestAccess guest, String tripId, String authorizationId, Response response) { }

    private Returned returnWhilePaymentsAreDown(Duration tripLength) {
        GuestAccess guest = journeys.guest("Duarte");
        VehicleView bike = journeys.bikeAt(network.hubNorthOf("Hub de partida", 20, 0, 5000));
        UUID reservation = journeys.reservationOf(guest, bike);
        String authorization = jdbc.queryForObject("SELECT payment_authorization_id FROM booking_reservation WHERE id = ?",
                String.class, reservation);
        Response unlocked = journeys.unlock(guest.token(), reservation, null);
        assertThat(unlocked.statusCode()).as(unlocked.asPrettyString()).isEqualTo(201);
        String tripId = unlocked.jsonPath().getString("id");
        clock.set(clock.instant().plus(tripLength));
        GuestAccess signedIn = journeys.signInAgain(guest);
        payments.unavailable(true);
        Response returned = TripJourneys.withCsrf().header("Authorization", "Bearer " + signedIn.token())
                .body("{\"hubCode\":\"" + network.hub("Hotel Alvina Mar", 30, 0) + "\"}")
                .post("/api/trips/{id}/return", tripId);
        return new Returned(signedIn, tripId, authorization, returned);
    }

    private Response charges(GuestAccess guest) {
        return given().accept(ContentType.JSON).header("Authorization", "Bearer " + guest.token()).get("/api/charges");
    }

    @Test
    void aReturnWhilePaymentsAreDownIsAcceptedAndTheSettlementIsRecoveredByTheRetryJob() {
        Returned returned = returnWhilePaymentsAreDown(Duration.ofMinutes(600));

        assertThat(returned.response().statusCode()).as(returned.response().asPrettyString()).isEqualTo(200);
        assertThat(returned.response().jsonPath().getString("settlement.status")).isEqualTo("FAILED");
        assertThat(returned.response().jsonPath().getBoolean("settlement.retrying")).isTrue();
        assertThat(charges(returned.guest()).jsonPath().getString("charges[0].status")).isEqualTo("FAILED");
        assertThat(jdbc.queryForObject("SELECT last_error FROM payment_charge WHERE trip_id = ?", String.class,
                UUID.fromString(returned.tripId()))).contains("indisponível");

        payments.unavailable(false);
        clock.set(clock.instant().plus(Duration.ofMinutes(1)));

        await().atMost(Duration.ofSeconds(15)).untilAsserted(() -> assertThat(journeys
                .trip(returned.guest().token(), returned.tripId()).jsonPath().getString("tripReturn.settlement.status"))
                .isEqualTo("CHARGED"));
        assertThat(payments.captured()).filteredOn(entry -> entry.getKey().equals(returned.authorizationId()))
                .containsExactly(java.util.Map.entry(returned.authorizationId(), 2500L));
        assertThat(jdbc.queryForObject("SELECT attempts FROM payment_charge WHERE trip_id = ?", Integer.class,
                UUID.fromString(returned.tripId()))).isEqualTo(2);
    }

    @Test
    void afterTheLastAttemptTheChargeStaysFailedAndIsShownAsNotRetrying() {
        Returned returned = returnWhilePaymentsAreDown(Duration.ofMinutes(30));
        for (int attempt = 2; attempt <= 3; attempt++) {
            clock.set(clock.instant().plus(Duration.ofMinutes(1)));
            int expected = attempt;
            await().atMost(Duration.ofSeconds(15)).until(() -> jdbc.queryForObject(
                    "SELECT attempts FROM payment_charge WHERE trip_id = ?", Integer.class,
                    UUID.fromString(returned.tripId())) == expected);
        }

        Response trip = journeys.trip(returned.guest().token(), returned.tripId());
        assertThat(trip.jsonPath().getString("tripReturn.settlement.status")).isEqualTo("FAILED");
        assertThat(trip.jsonPath().getBoolean("tripReturn.settlement.retrying")).isFalse();
        assertThat(payments.captured()).noneMatch(entry -> entry.getKey().equals(returned.authorizationId()));
    }
}
