package pt.marazul.trip;

import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import pt.marazul.fleet.api.VehicleView;
import pt.marazul.identity.api.IdentityController;
import pt.marazul.identity.application.StaffAccountService;
import pt.marazul.identity.domain.StaffRole;
import pt.marazul.support.TestcontainersConfiguration;
import pt.marazul.support.TripJourneys;
import pt.marazul.support.TripJourneys.GuestAccess;
import pt.marazul.telemetry.api.TelemetryReadingReceived;

import java.time.Clock;
import java.time.Duration;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "marazul.trip.expiry-interval=1h")
@Import({TestcontainersConfiguration.class, TripJourneys.Configuration.class,
        TripJourneys.BeforeTheReturnDeadline.class})
class TripApiIT {
    private static final String PASSWORD = "uma-palavra-passe-segura";

    @LocalServerPort
    int port;

    @Autowired
    StaffAccountService accounts;

    @Autowired
    ApplicationEventPublisher events;

    @Autowired
    Clock clock;

    @Autowired
    TripJourneys journeys;

    private TripJourneys.Network network;

    @BeforeEach
    void registerNetwork() {
        RestAssured.port = port;
        network = journeys.registerNetwork();
    }

    private String staffCookie() {
        String email = "rui-" + UUID.randomUUID() + "@marazul.test";
        accounts.create(email, "Rui Sampaio", PASSWORD, StaffRole.COORDINATOR);
        Response csrf = given().get("/api/auth/csrf");
        Response login = given().cookies(csrf.getCookies())
                .header(csrf.jsonPath().getString("headerName"), csrf.jsonPath().getString("token"))
                .contentType(ContentType.JSON).body("{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}")
                .post("/api/auth/login");
        assertThat(login.statusCode()).as(login.asPrettyString()).isEqualTo(200);
        return login.getCookie(IdentityController.AUTH_COOKIE);
    }

    private VehicleView bikeAtTheHotel() {
        return journeys.bikeAt(network.hub());
    }

    @Test
    void unlockingWithAPointOfInterestDestinationReturnsTheTripWithTheReturnRequirement() {
        GuestAccess marta = journeys.guest("Marta");
        VehicleView bike = bikeAtTheHotel();
        UUID reservation = journeys.reservationOf(marta, bike);

        Response created = journeys.unlock(marta.token(), reservation, network.viewpoint());

        assertThat(created.statusCode()).as(created.asPrettyString()).isEqualTo(201);
        assertThat(created.jsonPath().getString("reservationId")).isEqualTo(reservation.toString());
        assertThat(created.jsonPath().getString("vehicleId")).isEqualTo(bike.id().toString());
        assertThat(created.jsonPath().getString("vehicleCode")).isEqualTo(bike.code());
        assertThat(created.jsonPath().getString("originHubCode")).isEqualTo(network.hub());
        assertThat(created.jsonPath().getString("destinationCode")).isEqualTo(network.viewpoint());
        assertThat(created.jsonPath().getFloat("returnRequiredPercentage")).isEqualTo(24.3f);
        assertThat(created.jsonPath().getString("startedAt")).isNotBlank();
        assertThat(created.jsonPath().getMap("returnWarning")).isNull();
        assertThat(journeys.trip(marta.token(), created.jsonPath().getString("id")).statusCode()).isEqualTo(200);
    }

    @Test
    void unlockingWithoutADestinationHasNoReturnRequirement() {
        GuestAccess marta = journeys.guest("Marta");
        UUID reservation = journeys.reservationOf(marta, bikeAtTheHotel());

        Response created = journeys.unlock(marta.token(), reservation, null);

        assertThat(created.statusCode()).as(created.asPrettyString()).isEqualTo(201);
        assertThat(created.jsonPath().getString("destinationCode")).isNull();
        assertThat(created.jsonPath().getString("returnRequiredPercentage")).isNull();
    }

    @Test
    void aDestinationWithAHubHasNoReturnRequirement() {
        GuestAccess marta = journeys.guest("Marta");
        UUID reservation = journeys.reservationOf(marta, bikeAtTheHotel());

        Response created = journeys.unlock(marta.token(), reservation, network.beach());

        assertThat(created.statusCode()).as(created.asPrettyString()).isEqualTo(201);
        assertThat(created.jsonPath().getString("destinationCode")).isEqualTo(network.beach());
        assertThat(created.jsonPath().getString("returnRequiredPercentage")).isNull();
    }

    @Test
    void anUnknownDestinationIs400AndTheReservationIsKept() {
        GuestAccess marta = journeys.guest("Marta");
        UUID reservation = journeys.reservationOf(marta, bikeAtTheHotel());

        Response refused = journeys.unlock(marta.token(), reservation, "sitio-desconhecido");

        assertThat(refused.statusCode()).as(refused.asPrettyString()).isEqualTo(400);
        assertThat(refused.jsonPath().getString("type")).isEqualTo("urn:marazul:erro:pedido-invalido");
        assertThat(refused.jsonPath().getString("detail")).isEqualTo("Destino desconhecido.");
        assertThat(journeys.unlock(marta.token(), reservation, null).statusCode()).isEqualTo(201);
    }

    @Test
    void withoutATokenBothEndpointsAre401() {
        assertThat(journeys.unlock(null, UUID.randomUUID(), null).statusCode()).isEqualTo(401);
        assertThat(journeys.trip(null, UUID.randomUUID()).statusCode()).isEqualTo(401);
    }

    @Test
    void staffAreForbiddenOnBothEndpoints() {
        String cookie = staffCookie();

        Response post = TripJourneys.withCsrf().cookie(IdentityController.AUTH_COOKIE, cookie)
                .body(TripJourneys.unlockBody(UUID.randomUUID(), null)).post("/api/trips");
        Response read = given().cookie(IdentityController.AUTH_COOKIE, cookie).accept(ContentType.JSON)
                .get("/api/trips/{id}", UUID.randomUUID());

        assertThat(post.statusCode()).as(post.asPrettyString()).isEqualTo(403);
        assertThat(read.statusCode()).as(read.asPrettyString()).isEqualTo(403);
    }

    @Test
    void anotherGuestsReservationIs403() {
        GuestAccess marta = journeys.guest("Marta");
        GuestAccess pedro = journeys.guest("Pedro");
        UUID reservation = journeys.reservationOf(pedro, bikeAtTheHotel());

        Response refused = journeys.unlock(marta.token(), reservation, null);

        assertThat(refused.statusCode()).as(refused.asPrettyString()).isEqualTo(403);
    }

    @Test
    void anUnknownReservationIs404() {
        GuestAccess marta = journeys.guest("Marta");

        Response missing = journeys.unlock(marta.token(), UUID.randomUUID(), null);

        assertThat(missing.statusCode()).as(missing.asPrettyString()).isEqualTo(404);
        assertThat(missing.jsonPath().getString("type")).isEqualTo("urn:marazul:erro:nao-encontrado");
    }

    @Test
    void unlockingAfterThePickupWindowIs422WithBr6() {
        GuestAccess marta = journeys.guest("Marta");
        UUID reservation = journeys.reservationOf(marta, bikeAtTheHotel(), Duration.ofMinutes(16));

        Response late = journeys.unlock(marta.token(), reservation, null);

        assertThat(late.statusCode()).as(late.asPrettyString()).isEqualTo(422);
        assertThat(late.jsonPath().getString("rule")).isEqualTo("BR6");
    }

    @Test
    void anotherGuestOrAnUnknownTripIs404() {
        GuestAccess marta = journeys.guest("Marta");
        GuestAccess pedro = journeys.guest("Pedro");
        String tripId = journeys.unlock(marta.token(), journeys.reservationOf(marta, bikeAtTheHotel()), network.viewpoint())
                .jsonPath().getString("id");

        Response other = journeys.trip(pedro.token(), tripId);
        Response unknown = journeys.trip(marta.token(), UUID.randomUUID());

        assertThat(other.statusCode()).as(other.asPrettyString()).isEqualTo(404);
        assertThat(other.jsonPath().getString("type")).isEqualTo("urn:marazul:erro:nao-encontrado");
        assertThat(unknown.statusCode()).isEqualTo(404);
    }

    @Test
    void aReadingBelowTheRequirementShowsTheWarningOnTheTrip() {
        GuestAccess marta = journeys.guest("Marta");
        VehicleView bike = bikeAtTheHotel();
        String tripId = journeys.unlock(marta.token(), journeys.reservationOf(marta, bike), network.viewpoint())
                .jsonPath().getString("id");

        events.publishEvent(new TelemetryReadingReceived(bike.code(), clock.instant(), 24, false, null, false));

        Response trip = journeys.trip(marta.token(), tripId);
        assertThat(trip.jsonPath().getInt("returnWarning.batteryPercentage")).isEqualTo(24);
        assertThat(trip.jsonPath().getString("returnWarning.issuedAt")).isNotBlank();
    }
}
