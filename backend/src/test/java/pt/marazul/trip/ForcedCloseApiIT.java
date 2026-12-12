package pt.marazul.trip;

import io.restassured.RestAssured;
import io.restassured.response.Response;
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
import pt.marazul.identity.api.IdentityController;
import pt.marazul.identity.application.StaffAccountService;
import pt.marazul.identity.domain.StaffRole;
import pt.marazul.network.application.LocationService;
import pt.marazul.shared.infrastructure.ClockConfiguration;
import pt.marazul.support.ReturnNetwork;
import pt.marazul.support.TestcontainersConfiguration;
import pt.marazul.support.TripJourneys;
import pt.marazul.support.TripJourneys.GuestAccess;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "marazul.trip.expiry-interval=1h")
@Import({TestcontainersConfiguration.class, TripJourneys.Configuration.class, ForcedCloseApiIT.TestClock.class})
class ForcedCloseApiIT {
    private static final Instant T0 = Instant.parse("2026-12-09T08:00:00Z");
    private static final String PASSWORD = "palavra-passe-de-teste-1";

    @TestConfiguration(proxyBeanMethods = false)
    static class TestClock {
        @Bean
        @Primary
        MutableClock forcedCloseTestClock() {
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
    StaffAccountService accounts;

    @Autowired
    JdbcTemplate jdbc;

    private ReturnNetwork network;

    @BeforeEach
    void setUp() {
        RestAssured.port = port;
        clock.set(T0);
        network = new ReturnNetwork(locations, fleet);
    }

    private record StartedTrip(GuestAccess guest, VehicleView bike, UUID reservationId, String tripId) { }

    private StartedTrip tripOf(String name) {
        GuestAccess guest = journeys.guest(name);
        String origin = network.hubNorthOf("Hub de partida", 20, 0, 5000);
        VehicleView bike = journeys.bikeAt(origin);
        UUID reservation = journeys.reservationOf(guest, bike);
        Response unlocked = journeys.unlock(guest.token(), reservation, null);
        assertThat(unlocked.statusCode()).as(unlocked.asPrettyString()).isEqualTo(201);
        return new StartedTrip(guest, bike, reservation, unlocked.jsonPath().getString("id"));
    }

    private String sessionOf(StaffRole role, String name) {
        String email = role.name().toLowerCase() + "-" + System.nanoTime() + "@marazul.test";
        accounts.create(email, name, PASSWORD, role);
        Response login = TripJourneys.withCsrf()
                .body("{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}")
                .post("/api/auth/login");
        assertThat(login.statusCode()).as(login.asPrettyString()).isEqualTo(200);
        return login.getCookie(IdentityController.AUTH_COOKIE);
    }

    private Response forceClose(String staffSession, Object tripId) {
        return TripJourneys.withCsrf().cookie(IdentityController.AUTH_COOKIE, staffSession)
                .post("/api/trips/{id}/forced-close", tripId);
    }

    @Test
    void ruiForceClosesATenHourTripAndTheChargeCountsUntilTheClose() {
        StartedTrip trip = tripOf("Marta");
        clock.set(clock.instant().plus(Duration.ofHours(10)));

        Response closed = forceClose(sessionOf(StaffRole.COORDINATOR, "Rui Tavares"), trip.tripId());

        assertThat(closed.statusCode()).as(closed.asPrettyString()).isEqualTo(200);
        assertThat(closed.jsonPath().getLong("chargeCents")).isEqualTo(5600);
        assertThat(closed.jsonPath().getLong("durationSeconds")).isEqualTo(36_000);
        assertThat(closed.jsonPath().getString("hubCode")).isNull();
        assertThat(jdbc.queryForObject("SELECT hub_code FROM trip_return WHERE trip_id = ?", String.class,
                UUID.fromString(trip.tripId()))).isNull();
        assertThat(jdbc.queryForObject("SELECT status FROM booking_reservation WHERE id = ?", String.class,
                trip.reservationId())).isEqualTo("COMPLETED");
        assertThat(fleet.findById(trip.bike().id()).orElseThrow().status()).isEqualTo(VehicleView.Status.AVAILABLE);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM trip_return WHERE trip_id = ?", Integer.class,
                UUID.fromString(trip.tripId()))).isEqualTo(1);
    }

    @Test
    void aBikeWithAnOpenTicketGoesToMaintenanceAfterTheForcedClose() {
        StartedTrip trip = tripOf("Marta");
        fleet.takeOutOfService(trip.bike().id());
        clock.set(clock.instant().plus(Duration.ofHours(10)));

        Response closed = forceClose(sessionOf(StaffRole.COORDINATOR, "Rui Tavares"), trip.tripId());

        assertThat(closed.statusCode()).as(closed.asPrettyString()).isEqualTo(200);
        assertThat(fleet.findById(trip.bike().id()).orElseThrow().status()).isEqualTo(VehicleView.Status.MAINTENANCE);
    }

    @Test
    void theCoordinatorSeesTheTripsInProgressAndAClosedTripLeavesTheList() {
        StartedTrip trip = tripOf("Marta");
        clock.set(clock.instant().plus(Duration.ofHours(10)));
        String rui = sessionOf(StaffRole.COORDINATOR, "Rui Tavares");

        Response before = TripJourneys.withCsrf().cookie(IdentityController.AUTH_COOKIE, rui).get("/api/trips/in-progress");
        assertThat(before.statusCode()).as(before.asPrettyString()).isEqualTo(200);
        assertThat(before.jsonPath().getList("id", String.class)).contains(trip.tripId());
        assertThat(before.jsonPath().getLong("find { it.id == '" + trip.tripId() + "' }.elapsedSeconds"))
                .isEqualTo(36_000);

        forceClose(rui, trip.tripId());

        Response after = TripJourneys.withCsrf().cookie(IdentityController.AUTH_COOKIE, rui).get("/api/trips/in-progress");
        assertThat(after.jsonPath().getList("id", String.class)).doesNotContain(trip.tripId());
    }

    @Test
    void martaCannotForceCloseHerOwnTripAndItStaysInProgress() {
        StartedTrip trip = tripOf("Marta");

        Response refused = TripJourneys.withCsrf().header("Authorization", "Bearer " + trip.guest().token())
                .post("/api/trips/{id}/forced-close", trip.tripId());

        assertThat(refused.statusCode()).as(refused.asPrettyString()).isEqualTo(403);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM trip_return WHERE trip_id = ?", Integer.class,
                UUID.fromString(trip.tripId()))).isZero();
    }

    @Test
    void aTechnicianCannotForceCloseATrip() {
        StartedTrip trip = tripOf("Marta");

        assertThat(forceClose(sessionOf(StaffRole.TECHNICIAN, "Nídia Carvalho"), trip.tripId()).statusCode())
                .isEqualTo(403);
    }

    @Test
    void aTechnicianCannotSeeTheTripsInProgress() {
        String nidia = sessionOf(StaffRole.TECHNICIAN, "Nídia Carvalho");

        assertThat(TripJourneys.withCsrf().cookie(IdentityController.AUTH_COOKIE, nidia).get("/api/trips/in-progress")
                .statusCode()).isEqualTo(403);
    }

    @Test
    void forceClosingATripAlreadyReturnedIs409AndChargesOnce() {
        StartedTrip trip = tripOf("Marta");
        String hotel = network.hub("Hotel Alvina Mar", 12, 3);
        clock.set(clock.instant().plus(Duration.ofMinutes(30)));
        Response returned = TripJourneys.withCsrf().header("Authorization", "Bearer " + trip.guest().token())
                .body("{\"hubCode\":\"" + hotel + "\"}").post("/api/trips/{id}/return", trip.tripId());
        assertThat(returned.statusCode()).as(returned.asPrettyString()).isEqualTo(200);

        Response again = forceClose(sessionOf(StaffRole.COORDINATOR, "Rui Tavares"), trip.tripId());

        assertThat(again.statusCode()).as(again.asPrettyString()).isEqualTo(409);
        assertThat(again.jsonPath().getString("rule")).isEqualTo("TRIP_ALREADY_RETURNED");
        assertThat(jdbc.queryForObject("SELECT charge_cents FROM trip_return WHERE trip_id = ?", Long.class,
                UUID.fromString(trip.tripId()))).isEqualTo(250);
    }

    @Test
    void anUnknownTripIs404() {
        assertThat(forceClose(sessionOf(StaffRole.COORDINATOR, "Rui Tavares"), UUID.randomUUID()).statusCode())
                .isEqualTo(404);
    }

    @Test
    void withoutASessionTheForcedCloseIs401() {
        assertThat(TripJourneys.withCsrf().post("/api/trips/{id}/forced-close", UUID.randomUUID()).statusCode())
                .isEqualTo(401);
    }
}
