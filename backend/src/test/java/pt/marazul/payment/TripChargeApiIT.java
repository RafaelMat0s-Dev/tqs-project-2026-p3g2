package pt.marazul.payment;

import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import pt.marazul.contract.application.ContractService;
import pt.marazul.contract.domain.ContractTerms;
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
import java.time.LocalTime;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "marazul.trip.expiry-interval=1h")
@Import({TestcontainersConfiguration.class, TripJourneys.Configuration.class, TripChargeApiIT.TestClock.class})
class TripChargeApiIT {
    private static final Instant T0 = Instant.parse("2026-12-08T09:00:00Z");
    private static final String PASSWORD = "palavra-passe-do-rui";

    @TestConfiguration(proxyBeanMethods = false)
    static class TestClock {
        @Bean
        @Primary
        MutableClock chargeTestClock() {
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
    ContractService contracts;

    @Autowired
    StaffAccountService accounts;

    @Autowired
    JdbcTemplate jdbc;

    private ReturnNetwork network;
    private String hotel;

    @BeforeEach
    void setUp() {
        RestAssured.port = port;
        clock.set(T0);
        network = new ReturnNetwork(locations, fleet);
        hotel = network.hub("Hotel Alvina Mar", 30, 0);
    }

    private record StartedTrip(GuestAccess guest, VehicleView bike, String tripId) {
        StartedTrip withGuest(GuestAccess signedIn) {
            return new StartedTrip(signedIn, bike, tripId);
        }
    }

    private StartedTrip tripOf(GuestAccess guest, String paymentMethod) {
        VehicleView bike = journeys.bikeAt(network.hubNorthOf("Hub de partida", 20, 0, 5000));
        Response reserved = TripJourneys.withCsrf().header("Authorization", "Bearer " + guest.token())
                .body("{\"vehicleId\":\"" + bike.id() + "\",\"paymentMethod\":\"" + paymentMethod + "\"}")
                .post("/api/bookings");
        assertThat(reserved.statusCode()).as(reserved.asPrettyString()).isEqualTo(201);
        Response unlocked = journeys.unlock(guest.token(), UUID.fromString(reserved.jsonPath().getString("id")), null);
        assertThat(unlocked.statusCode()).as(unlocked.asPrettyString()).isEqualTo(201);
        return new StartedTrip(guest, bike, unlocked.jsonPath().getString("id"));
    }

    private StartedTrip tripOf(String name, String paymentMethod) {
        return tripOf(journeys.guest(name), paymentMethod);
    }

    private StartedTrip tripOf(String name) {
        return tripOf(name, "tok_visa");
    }

    private StartedTrip after(StartedTrip trip, Duration duration) {
        clock.set(clock.instant().plus(duration));
        return trip.withGuest(journeys.signInAgain(trip.guest()));
    }

    private Response returnNow(StartedTrip trip) {
        Response returned = TripJourneys.withCsrf().header("Authorization", "Bearer " + trip.guest().token())
                .body("{\"hubCode\":\"" + hotel + "\"}").post("/api/trips/{id}/return", trip.tripId());
        assertThat(returned.statusCode()).as(returned.asPrettyString()).isEqualTo(200);
        return returned;
    }

    private Response chargesOf(String token) {
        var request = given().accept(ContentType.JSON);
        return (token == null ? request : request.header("Authorization", "Bearer " + token)).get("/api/charges");
    }

    @Test
    void a30MinuteTripCaptures250CentsAndReleasesTheRestOfTheDeposit() {
        StartedTrip trip = after(tripOf("Marta"), Duration.ofMinutes(30));

        Response returned = returnNow(trip);

        assertThat(returned.jsonPath().getLong("chargeCents")).isEqualTo(250);
        assertThat(returned.jsonPath().getLong("settlement.depositCents")).isEqualTo(2500);
        assertThat(returned.jsonPath().getLong("settlement.capturedCents")).isEqualTo(250);
        assertThat(returned.jsonPath().getLong("settlement.releasedCents")).isEqualTo(2250);
        assertThat(returned.jsonPath().getLong("settlement.extraCents")).isZero();
        assertThat(returned.jsonPath().getString("settlement.status")).isEqualTo("CAPTURED");
        assertThat(journeys.trip(trip.guest().token(), trip.tripId()).jsonPath()
                .getString("tripReturn.settlement.status")).isEqualTo("CAPTURED");
    }

    @ParameterizedTest(name = "uma viagem de {0} min tem {1} cêntimos de sobretaxa e custa {2}")
    @CsvSource({"245, 0, 1325", "246, 10, 1340", "600, 2500, 5600"})
    void theSurchargeStartsAfterTheToleranceAndStopsAtTheCap(long minutes, long surchargeCents, long chargeCents) {
        StartedTrip trip = after(tripOf("Pedro"), Duration.ofMinutes(minutes));

        Response returned = returnNow(trip);

        assertThat(returned.jsonPath().getLong("surchargeCents")).isEqualTo(surchargeCents);
        assertThat(returned.jsonPath().getLong("chargeCents")).isEqualTo(chargeCents);
        assertThat(jdbc.queryForObject("SELECT surcharge_cents FROM trip_return WHERE trip_id = ?", Long.class,
                UUID.fromString(trip.tripId()))).isEqualTo(surchargeCents);
    }

    @Test
    void a56EuroTripCaptures25EurosAndCharges31EurosSeparately() {
        StartedTrip trip = after(tripOf("Duarte"), Duration.ofMinutes(600));

        Response returned = returnNow(trip);

        assertThat(returned.jsonPath().getLong("settlement.capturedCents")).isEqualTo(2500);
        assertThat(returned.jsonPath().getLong("settlement.releasedCents")).isZero();
        assertThat(returned.jsonPath().getLong("settlement.extraCents")).isEqualTo(3100);
        assertThat(returned.jsonPath().getString("settlement.status")).isEqualTo("CHARGED");
        assertThat(chargesOf(trip.guest().token()).jsonPath().getLong("pendingCents")).isZero();
    }

    @Test
    void aDeclinedSeparateChargeKeepsTheReturnAndLeaves31EurosPending() {
        StartedTrip trip = after(tripOf("Duarte", "tok_chargeCustomerFail"), Duration.ofMinutes(600));

        Response returned = returnNow(trip);

        assertThat(returned.jsonPath().getString("settlement.status")).isEqualTo("PENDING");
        assertThat(returned.jsonPath().getLong("settlement.capturedCents")).isEqualTo(2500);
        VehicleView bike = fleet.findById(trip.bike().id()).orElseThrow();
        assertThat(bike.status()).isEqualTo(VehicleView.Status.AVAILABLE);
        assertThat(bike.baseHubCode()).isEqualTo(hotel);
        Response charges = chargesOf(trip.guest().token());
        assertThat(charges.statusCode()).isEqualTo(200);
        assertThat(charges.jsonPath().getLong("pendingCents")).isEqualTo(3100);
        assertThat(charges.jsonPath().getString("charges[0].tripId")).isEqualTo(trip.tripId());
        assertThat(charges.jsonPath().getString("charges[0].status")).isEqualTo("PENDING");
        assertThat(charges.jsonPath().getLong("charges[0].pendingCents")).isEqualTo(3100);
    }

    @Test
    void returningTwiceRecordsASingleCharge() {
        StartedTrip trip = after(tripOf("Marta"), Duration.ofMinutes(30));
        returnNow(trip);

        Response again = TripJourneys.withCsrf().header("Authorization", "Bearer " + trip.guest().token())
                .body("{\"hubCode\":\"" + hotel + "\"}").post("/api/trips/{id}/return", trip.tripId());

        assertThat(again.statusCode()).isEqualTo(409);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM payment_charge WHERE trip_id = ?", Integer.class,
                UUID.fromString(trip.tripId()))).isEqualTo(1);
        assertThat(chargesOf(trip.guest().token()).jsonPath().getList("charges")).hasSize(1);
    }

    @Test
    void aShorterMaximumDurationPublishedDuringTheTripDoesNotAddSurcharge() {
        StartedTrip trip = tripOf("Marta");
        contracts.publish(new ContractTerms(100, 5, 2500, 10, 5, 2500, 4, 24, 72, 25, 15, 180, 16, 18, 150, 6, 150,
                LocalTime.of(18, 0), 15),
                clock.instant().plus(Duration.ofMinutes(1)));

        Response returned = returnNow(after(trip, Duration.ofMinutes(245)));

        assertThat(returned.jsonPath().getInt("contractVersion")).isEqualTo(1);
        assertThat(returned.jsonPath().getLong("surchargeCents")).isZero();
        assertThat(returned.jsonPath().getLong("chargeCents")).isEqualTo(1325);
    }

    @Test
    void eachGuestSeesOnlyHerOwnCharges() {
        StartedTrip trip = after(tripOf("Marta"), Duration.ofMinutes(30));
        returnNow(trip);
        GuestAccess pedro = journeys.guest("Pedro");

        Response charges = chargesOf(pedro.token());

        assertThat(charges.statusCode()).isEqualTo(200);
        assertThat(charges.jsonPath().getList("charges")).isEmpty();
        assertThat(charges.jsonPath().getLong("pendingCents")).isZero();
    }

    @Test
    void withoutASessionTheChargesAre401() {
        assertThat(chargesOf(null).statusCode()).isEqualTo(401);
    }

    @Test
    void staffCannotReadAGuestsCharges() {
        String email = "rui-" + UUID.randomUUID() + "@marazul.test";
        accounts.create(email, "Rui Sampaio", PASSWORD, StaffRole.COORDINATOR);
        Response csrf = given().get("/api/auth/csrf");
        Response login = given().cookies(csrf.getCookies())
                .header(csrf.jsonPath().getString("headerName"), csrf.jsonPath().getString("token"))
                .contentType(ContentType.JSON).body("{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}")
                .post("/api/auth/login");

        Response charges = given().cookie(IdentityController.AUTH_COOKIE, login.getCookie(IdentityController.AUTH_COOKIE))
                .accept(ContentType.JSON).get("/api/charges");

        assertThat(charges.statusCode()).as(charges.asPrettyString()).isEqualTo(403);
    }

    @Test
    void guestHistoryShowsFinishedAndOngoingTripsWithBreakdownAndPendingHighlight() {
        GuestAccess marta = journeys.guest("Marta");
        StartedTrip first = after(tripOf(marta, "tok_visa"), Duration.ofMinutes(30));
        returnNow(first);
        marta = journeys.signInAgain(first.guest());
        StartedTrip second = after(tripOf(marta, "tok_chargeCustomerFail"), Duration.ofMinutes(600));
        returnNow(second);
        marta = journeys.signInAgain(second.guest());
        StartedTrip ongoing = after(tripOf(marta, "tok_visa"), Duration.ofMinutes(15));
        marta = ongoing.guest();

        Response history = given().header("Authorization", "Bearer " + marta.token())
                .accept(ContentType.JSON).get("/api/trips?mine");

        assertThat(history.statusCode()).as(history.asPrettyString()).isEqualTo(200);
        assertThat(history.jsonPath().getList("$")).hasSize(3);
        assertThat(history.jsonPath().getString("[0].id")).isEqualTo(ongoing.tripId());
        assertThat(history.jsonPath().getString("[0].status")).isEqualTo("IN_PROGRESS");
        assertThat(history.jsonPath().getLong("[0].unlockFeeCents")).isEqualTo(100);
        assertThat(history.jsonPath().getString("[1].id")).isEqualTo(second.tripId());
        assertThat(history.jsonPath().getString("[1].status")).isEqualTo("FINISHED");
        assertThat(history.jsonPath().getLong("[1].surchargeCents")).isEqualTo(2500);
        assertThat(history.jsonPath().getLong("[1].pendingCents")).isEqualTo(3100);
        assertThat(history.jsonPath().getString("[2].id")).isEqualTo(first.tripId());
        assertThat(history.jsonPath().getString("[2].status")).isEqualTo("FINISHED");
        assertThat(history.jsonPath().getLong("[2].chargeCents")).isEqualTo(250);
    }

    @Test
    void authenticatedGuestRequestingAnotherGuestsHistoryGets403() {
        GuestAccess marta = journeys.guest("Marta");
        GuestAccess pedro = journeys.guest("Pedro");

        Response tripsResponse = given().header("Authorization", "Bearer " + marta.token())
                .accept(ContentType.JSON).get("/api/trips?guestId=" + pedro.guestId());
        Response chargesResponse = given().header("Authorization", "Bearer " + marta.token())
                .accept(ContentType.JSON).get("/api/charges/" + pedro.guestId());

        assertThat(tripsResponse.statusCode()).isEqualTo(403);
        assertThat(chargesResponse.statusCode()).isEqualTo(403);
    }
}
