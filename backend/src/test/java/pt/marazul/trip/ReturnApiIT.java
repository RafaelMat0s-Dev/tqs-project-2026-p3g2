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
import pt.marazul.contract.application.ContractService;
import pt.marazul.contract.domain.ContractTerms;
import pt.marazul.cucumber.MutableClock;
import pt.marazul.fleet.api.FleetApi;
import pt.marazul.fleet.api.VehicleView;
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

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "marazul.trip.expiry-interval=1h")
@Import({TestcontainersConfiguration.class, TripJourneys.Configuration.class, ReturnApiIT.TestClock.class})
class ReturnApiIT {
    private static final Instant T0 = Instant.parse("2026-12-07T10:00:00Z");

    @TestConfiguration(proxyBeanMethods = false)
    static class TestClock {
        @Bean
        @Primary
        MutableClock returnTestClock() {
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

    private Response giveBack(String token, Object tripId, String hubCode) {
        var request = TripJourneys.withCsrf().body("{\"hubCode\":\"" + hubCode + "\"}");
        return (token == null ? request : request.header("Authorization", "Bearer " + token))
                .post("/api/trips/{id}/return", tripId);
    }

    @Test
    void martaReturnsAtHotelAlvinaMarAfter30MinutesPays250CentsAndTheBikeIsAvailableThere() {
        StartedTrip trip = tripOf("Marta");
        String hotel = network.hub("Hotel Alvina Mar", 12, 3);
        clock.set(clock.instant().plus(Duration.ofMinutes(30)));

        Response returned = giveBack(trip.guest().token(), trip.tripId(), hotel);

        assertThat(returned.statusCode()).as(returned.asPrettyString()).isEqualTo(200);
        assertThat(returned.jsonPath().getLong("chargeCents")).isEqualTo(250);
        assertThat(returned.jsonPath().getLong("chargedMinutes")).isEqualTo(30);
        assertThat(returned.jsonPath().getLong("durationSeconds")).isEqualTo(1800);
        assertThat(returned.jsonPath().getString("hubCode")).isEqualTo(hotel);
        VehicleView bike = fleet.findById(trip.bike().id()).orElseThrow();
        assertThat(bike.status()).isEqualTo(VehicleView.Status.AVAILABLE);
        assertThat(bike.baseHubCode()).isEqualTo(hotel);
        assertThat(jdbc.queryForObject("SELECT status FROM booking_reservation WHERE id = ?", String.class,
                trip.reservationId())).isEqualTo("COMPLETED");
        assertThat(journeys.trip(trip.guest().token(), trip.tripId()).jsonPath().getLong("tripReturn.chargeCents"))
                .isEqualTo(250);
    }

    @Test
    void oneSecondMoreThan30MinutesCosts255Cents() {
        StartedTrip trip = tripOf("Marta");
        String hotel = network.hub("Hotel Alvina Mar", 12, 3);
        clock.set(clock.instant().plus(Duration.ofSeconds(1801)));

        Response returned = giveBack(trip.guest().token(), trip.tripId(), hotel);

        assertThat(returned.statusCode()).as(returned.asPrettyString()).isEqualTo(200);
        assertThat(returned.jsonPath().getLong("chargeCents")).isEqualTo(255);
    }

    @Test
    void theReturnUsesTheContractVersionOfTheReservationEvenAfterANewVersionIsPublished() {
        StartedTrip trip = tripOf("Marta");
        String hotel = network.hub("Hotel Alvina Mar", 12, 3);
        contracts.publish(new ContractTerms(500, 50, 2500, 10, 5, 2500, 4, 24, 72, 25, 15, 240, 16, 18, 150, 6, 150,
                LocalTime.of(18, 0), 15),
                clock.instant().plus(Duration.ofMinutes(1)));
        clock.set(clock.instant().plus(Duration.ofMinutes(30)));

        Response returned = giveBack(trip.guest().token(), trip.tripId(), hotel);

        assertThat(returned.statusCode()).as(returned.asPrettyString()).isEqualTo(200);
        assertThat(returned.jsonPath().getInt("contractVersion")).isEqualTo(1);
        assertThat(returned.jsonPath().getLong("chargeCents")).isEqualTo(250);
    }

    @Test
    void aFullHubIs422WithBr12AndProposesTheNearestHubWithFreeDocks() {
        StartedTrip trip = tripOf("Duarte");
        String beach = network.hub("Praia da Ribeira", 12, 12);
        network.hubNorthOf("São Brás", 12, 9, 650);
        network.hubNorthOf("Hub distante", 12, 0, 900);

        Response refused = giveBack(trip.guest().token(), trip.tripId(), beach);

        assertThat(refused.statusCode()).as(refused.asPrettyString()).isEqualTo(422);
        assertThat(refused.jsonPath().getString("rule")).isEqualTo("BR12");
        assertThat(refused.jsonPath().getString("alternativeHubName")).isEqualTo("São Brás");
        assertThat(refused.jsonPath().getLong("alternativeHubDistanceMeters")).isEqualTo(650);
        assertThat(refused.jsonPath().getString("operatorContact")).isNull();
        assertThat(fleet.findById(trip.bike().id()).orElseThrow().status()).isEqualTo(VehicleView.Status.IN_USE);
        assertThat(journeys.trip(trip.guest().token(), trip.tripId()).jsonPath().getMap("tripReturn")).isNull();
    }

    @Test
    void aFullHubWithoutAnotherHubWithFreeDocksWithin1000MetresGivesTheOperatorContact() {
        StartedTrip trip = tripOf("Marta");
        String beach = network.hub("Praia da Ribeira", 12, 12);
        network.hubNorthOf("Hub cheio", 4, 4, 300);
        network.hubNorthOf("Hub longe", 12, 0, 1001);

        Response refused = giveBack(trip.guest().token(), trip.tripId(), beach);

        assertThat(refused.statusCode()).as(refused.asPrettyString()).isEqualTo(422);
        assertThat(refused.jsonPath().getString("rule")).isEqualTo("BR12");
        assertThat(refused.jsonPath().getString("alternativeHubCode")).isNull();
        assertThat(refused.jsonPath().getString("operatorContact")).isEqualTo("operacoes@marazul.test");
    }

    @Test
    void aHubExactly1000MetresAwayIsStillProposed() {
        StartedTrip trip = tripOf("Marta");
        String beach = network.hub("Praia da Ribeira", 12, 12);
        network.hubNorthOf("Hub no limite", 12, 0, 1000);

        Response refused = giveBack(trip.guest().token(), trip.tripId(), beach);

        assertThat(refused.statusCode()).as(refused.asPrettyString()).isEqualTo(422);
        assertThat(refused.jsonPath().getLong("alternativeHubDistanceMeters")).isEqualTo(1000);
    }

    @Test
    void anotherGuestsTripIs404AndStaysInProgress() {
        StartedTrip trip = tripOf("Marta");
        GuestAccess pedro = journeys.guest("Pedro");
        String hotel = network.hub("Hotel Alvina Mar", 12, 3);

        Response refused = giveBack(pedro.token(), trip.tripId(), hotel);

        assertThat(refused.statusCode()).as(refused.asPrettyString()).isEqualTo(404);
        assertThat(fleet.findById(trip.bike().id()).orElseThrow().status()).isEqualTo(VehicleView.Status.IN_USE);
    }

    @Test
    void anUnknownTripIs404() {
        GuestAccess marta = journeys.guest("Marta");

        assertThat(giveBack(marta.token(), UUID.randomUUID(), network.hub("Hotel Alvina Mar", 12, 0)).statusCode())
                .isEqualTo(404);
    }

    @Test
    void returningTwiceIs409AndChargesOnce() {
        StartedTrip trip = tripOf("Marta");
        String hotel = network.hub("Hotel Alvina Mar", 12, 3);
        assertThat(giveBack(trip.guest().token(), trip.tripId(), hotel).statusCode()).isEqualTo(200);

        Response again = giveBack(trip.guest().token(), trip.tripId(), hotel);

        assertThat(again.statusCode()).as(again.asPrettyString()).isEqualTo(409);
        assertThat(again.jsonPath().getString("rule")).isEqualTo("TRIP_ALREADY_RETURNED");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM trip_return WHERE trip_id = ?", Integer.class,
                UUID.fromString(trip.tripId()))).isEqualTo(1);
    }

    @Test
    void anUnknownHubIs400() {
        StartedTrip trip = tripOf("Marta");

        Response refused = giveBack(trip.guest().token(), trip.tripId(), "hub-que-nao-existe");

        assertThat(refused.statusCode()).as(refused.asPrettyString()).isEqualTo(400);
    }

    @Test
    void withoutASessionReturningIs401() {
        assertThat(giveBack(null, UUID.randomUUID(), "hotel-alvina-mar").statusCode()).isEqualTo(401);
    }

    @Test
    void afterReturningTheGuestCanReserveAgain() {
        StartedTrip trip = tripOf("Marta");
        String hotel = network.hub("Hotel Alvina Mar", 12, 3);
        assertThat(giveBack(trip.guest().token(), trip.tripId(), hotel).statusCode()).isEqualTo(200);

        Response reserved = TripJourneys.withCsrf().header("Authorization", "Bearer " + trip.guest().token())
                .body("{\"vehicleId\":\"" + trip.bike().id() + "\",\"paymentMethod\":\"tok_visa\"}")
                .post("/api/bookings");

        assertThat(reserved.statusCode()).as(reserved.asPrettyString()).isEqualTo(201);
    }
}
