package pt.marazul.trip;

import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import pt.marazul.booking.application.ReservationRepository;
import pt.marazul.booking.application.VehicleRepository;
import pt.marazul.fleet.api.FleetApi;
import pt.marazul.fleet.api.VehicleView;
import pt.marazul.identity.api.IdentityController;
import pt.marazul.identity.application.CodeHasher;
import pt.marazul.identity.application.GuestDirectory;
import pt.marazul.identity.application.StaffAccountService;
import pt.marazul.identity.domain.Guest;
import pt.marazul.identity.domain.StaffRole;
import pt.marazul.identity.domain.Stay;
import pt.marazul.network.application.LocationService;
import pt.marazul.network.application.SegmentService;
import pt.marazul.network.domain.Location;
import pt.marazul.network.domain.Segment;
import pt.marazul.support.HubFixtures;
import pt.marazul.support.ReservationFixtures;
import pt.marazul.support.TestcontainersConfiguration;
import pt.marazul.telemetry.api.TelemetryReadingReceived;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "marazul.trip.expiry-interval=1h")
@Import(TestcontainersConfiguration.class)
class TripApiIT {
    private static final AtomicInteger ORIGINS = new AtomicInteger();
    private static final String PASSWORD = "uma-palavra-passe-segura";

    private record GuestAccess(UUID guestId, String token) { }

    @LocalServerPort
    int port;

    @Autowired
    GuestDirectory directory;

    @Autowired
    CodeHasher hasher;

    @Autowired
    StaffAccountService accounts;

    @Autowired
    FleetApi fleet;

    @Autowired
    ApplicationEventPublisher events;

    @Autowired
    Clock clock;

    @Autowired
    ReservationRepository reservations;

    @Autowired
    VehicleRepository vehicles;

    @Autowired
    LocationService locations;

    @Autowired
    SegmentService segments;

    private final String suffix = UUID.randomUUID().toString().substring(0, 8);
    private final String hub = "hotel-alvina-mar-" + suffix;
    private final String viewpoint = "miradouro-costa-norte-" + suffix;
    private final String beach = "praia-da-ribeira-" + suffix;

    @BeforeEach
    void network() {
        RestAssured.port = port;
        locations.register(Location.hub(hub, "Hotel Alvina Mar", 32.65, -16.91, 20));
        locations.register(Location.hub(beach, "Praia da Ribeira", 32.66, -16.93, 12));
        locations.register(Location.pointOfInterest(viewpoint, "Miradouro da Costa Norte", 32.85, -17.02));
        segments.register(new Segment(hub, viewpoint, 6200, 410, 0));
        segments.register(new Segment(hub, beach, 7000, 60, 10));
    }

    private GuestAccess guest(String name) {
        Instant now = clock.instant();
        Stay stay = new Stay(UUID.randomUUID(), "ref-" + UUID.randomUUID(), now.minus(Duration.ofDays(1)), now.plus(Duration.ofDays(7)));
        directory.save(stay);
        String code = "CODE-" + UUID.randomUUID();
        Guest guest = new Guest(UUID.randomUUID(), stay.id(), name.toLowerCase() + "-" + UUID.randomUUID(), name,
                LocalDate.of(1990, 4, 12), hasher.hash(code), null, null);
        directory.save(guest);
        Response csrf = given().get("/api/auth/csrf");
        Response login = given().cookies(csrf.getCookies())
                .header(csrf.jsonPath().getString("headerName"), csrf.jsonPath().getString("token"))
                .header("X-Forwarded-For", "192.0.2." + ORIGINS.incrementAndGet())
                .contentType(ContentType.JSON).body("{\"code\":\"" + code + "\"}").post("/api/auth/guest");
        assertThat(login.statusCode()).as(login.asPrettyString()).isEqualTo(200);
        return new GuestAccess(guest.id(), login.jsonPath().getString("token"));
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
        return HubFixtures.availableBike(fleet, events, hub, "E_BIKE", 80);
    }

    private UUID reservationOf(GuestAccess guest, VehicleView bike) {
        return ReservationFixtures.reserved(reservations, vehicles, bike.id(), guest.guestId().toString(),
                clock.instant().minus(Duration.ofMinutes(1)));
    }

    private RequestSpecification withCsrf() {
        Response csrf = given().get("/api/auth/csrf");
        return given().cookies(csrf.getCookies())
                .header(csrf.jsonPath().getString("headerName"), csrf.jsonPath().getString("token"))
                .contentType(ContentType.JSON).accept(ContentType.JSON);
    }

    private Response unlock(String token, String body) {
        RequestSpecification request = withCsrf().body(body);
        return (token == null ? request : request.header("Authorization", "Bearer " + token)).post("/api/trips");
    }

    private static String body(UUID reservationId, String destination) {
        return destination == null ? "{\"reservationId\":\"" + reservationId + "\"}"
                : "{\"reservationId\":\"" + reservationId + "\",\"destinationCode\":\"" + destination + "\"}";
    }

    private Response get(String token, Object tripId) {
        RequestSpecification request = given().accept(ContentType.JSON);
        return (token == null ? request : request.header("Authorization", "Bearer " + token)).get("/api/trips/{id}", tripId);
    }

    @Test
    void unlockingWithAPointOfInterestDestinationReturnsTheTripWithTheReturnRequirement() {
        GuestAccess marta = guest("Marta");
        VehicleView bike = bikeAtTheHotel();
        UUID reservation = reservationOf(marta, bike);

        Response created = unlock(marta.token(), body(reservation, viewpoint));

        assertThat(created.statusCode()).as(created.asPrettyString()).isEqualTo(201);
        assertThat(created.jsonPath().getString("reservationId")).isEqualTo(reservation.toString());
        assertThat(created.jsonPath().getString("vehicleId")).isEqualTo(bike.id().toString());
        assertThat(created.jsonPath().getString("vehicleCode")).isEqualTo(bike.code());
        assertThat(created.jsonPath().getString("originHubCode")).isEqualTo(hub);
        assertThat(created.jsonPath().getString("destinationCode")).isEqualTo(viewpoint);
        assertThat(created.jsonPath().getFloat("returnRequiredPercentage")).isEqualTo(24.3f);
        assertThat(created.jsonPath().getString("startedAt")).isNotBlank();
        assertThat(created.jsonPath().getMap("returnWarning")).isNull();
        assertThat(get(marta.token(), created.jsonPath().getString("id")).statusCode()).isEqualTo(200);
    }

    @Test
    void unlockingWithoutADestinationHasNoReturnRequirement() {
        GuestAccess marta = guest("Marta");
        UUID reservation = reservationOf(marta, bikeAtTheHotel());

        Response created = unlock(marta.token(), body(reservation, null));

        assertThat(created.statusCode()).as(created.asPrettyString()).isEqualTo(201);
        assertThat(created.jsonPath().getString("destinationCode")).isNull();
        assertThat(created.jsonPath().getString("returnRequiredPercentage")).isNull();
    }

    @Test
    void aDestinationWithAHubHasNoReturnRequirement() {
        GuestAccess marta = guest("Marta");
        UUID reservation = reservationOf(marta, bikeAtTheHotel());

        Response created = unlock(marta.token(), body(reservation, beach));

        assertThat(created.statusCode()).as(created.asPrettyString()).isEqualTo(201);
        assertThat(created.jsonPath().getString("destinationCode")).isEqualTo(beach);
        assertThat(created.jsonPath().getString("returnRequiredPercentage")).isNull();
    }

    @Test
    void anUnknownDestinationIs400AndTheReservationIsKept() {
        GuestAccess marta = guest("Marta");
        UUID reservation = reservationOf(marta, bikeAtTheHotel());

        Response refused = unlock(marta.token(), body(reservation, "sitio-desconhecido"));

        assertThat(refused.statusCode()).as(refused.asPrettyString()).isEqualTo(400);
        assertThat(refused.jsonPath().getString("type")).isEqualTo("urn:marazul:erro:pedido-invalido");
        assertThat(refused.jsonPath().getString("detail")).isEqualTo("Destino desconhecido.");
        assertThat(unlock(marta.token(), body(reservation, null)).statusCode()).isEqualTo(201);
    }

    @Test
    void withoutATokenBothEndpointsAre401() {
        assertThat(unlock(null, body(UUID.randomUUID(), null)).statusCode()).isEqualTo(401);
        assertThat(get(null, UUID.randomUUID()).statusCode()).isEqualTo(401);
    }

    @Test
    void staffAreForbiddenOnBothEndpoints() {
        String cookie = staffCookie();

        Response post = withCsrf().cookie(IdentityController.AUTH_COOKIE, cookie).body(body(UUID.randomUUID(), null)).post("/api/trips");
        Response read = given().cookie(IdentityController.AUTH_COOKIE, cookie).accept(ContentType.JSON)
                .get("/api/trips/{id}", UUID.randomUUID());

        assertThat(post.statusCode()).as(post.asPrettyString()).isEqualTo(403);
        assertThat(read.statusCode()).as(read.asPrettyString()).isEqualTo(403);
    }

    @Test
    void anotherGuestsReservationIs403() {
        GuestAccess marta = guest("Marta");
        GuestAccess pedro = guest("Pedro");
        UUID reservation = reservationOf(pedro, bikeAtTheHotel());

        Response refused = unlock(marta.token(), body(reservation, null));

        assertThat(refused.statusCode()).as(refused.asPrettyString()).isEqualTo(403);
    }

    @Test
    void anUnknownReservationIs404() {
        GuestAccess marta = guest("Marta");

        Response missing = unlock(marta.token(), body(UUID.randomUUID(), null));

        assertThat(missing.statusCode()).as(missing.asPrettyString()).isEqualTo(404);
        assertThat(missing.jsonPath().getString("type")).isEqualTo("urn:marazul:erro:nao-encontrado");
    }

    @Test
    void unlockingAfterThePickupWindowIs422WithBr6() {
        GuestAccess marta = guest("Marta");
        UUID reservation = ReservationFixtures.reserved(reservations, vehicles, bikeAtTheHotel().id(),
                marta.guestId().toString(), clock.instant().minus(Duration.ofMinutes(16)));

        Response late = unlock(marta.token(), body(reservation, null));

        assertThat(late.statusCode()).as(late.asPrettyString()).isEqualTo(422);
        assertThat(late.jsonPath().getString("rule")).isEqualTo("BR6");
    }

    @Test
    void anotherGuestOrAnUnknownTripIs404() {
        GuestAccess marta = guest("Marta");
        GuestAccess pedro = guest("Pedro");
        String tripId = unlock(marta.token(), body(reservationOf(marta, bikeAtTheHotel()), viewpoint)).jsonPath().getString("id");

        Response other = get(pedro.token(), tripId);
        Response unknown = get(marta.token(), UUID.randomUUID());

        assertThat(other.statusCode()).as(other.asPrettyString()).isEqualTo(404);
        assertThat(other.jsonPath().getString("type")).isEqualTo("urn:marazul:erro:nao-encontrado");
        assertThat(unknown.statusCode()).isEqualTo(404);
    }

    @Test
    void aReadingBelowTheRequirementShowsTheWarningOnTheTrip() {
        GuestAccess marta = guest("Marta");
        VehicleView bike = bikeAtTheHotel();
        String tripId = unlock(marta.token(), body(reservationOf(marta, bike), viewpoint)).jsonPath().getString("id");

        events.publishEvent(new TelemetryReadingReceived(bike.code(), clock.instant(), 24, false, null, false));

        Response trip = get(marta.token(), tripId);
        assertThat(trip.jsonPath().getInt("returnWarning.batteryPercentage")).isEqualTo(24);
        assertThat(trip.jsonPath().getString("returnWarning.issuedAt")).isNotBlank();
    }
}
