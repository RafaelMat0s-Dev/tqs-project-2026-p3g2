package pt.marazul.booking;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import pt.marazul.fleet.api.FleetApi;
import pt.marazul.fleet.api.VehicleView;
import pt.marazul.identity.api.IdentityController;
import pt.marazul.identity.application.CodeHasher;
import pt.marazul.identity.application.GuestDirectory;
import pt.marazul.identity.application.StaffAccountService;
import pt.marazul.identity.domain.Guest;
import pt.marazul.identity.domain.StaffRole;
import pt.marazul.identity.domain.Stay;
import pt.marazul.support.FleetFixtures;
import pt.marazul.support.RecordingPaymentGateway;
import pt.marazul.support.TestcontainersConfiguration;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"marazul.booking.activation-interval=100ms", "marazul.trip.expiry-interval=1h"})
@Import({TestcontainersConfiguration.class, RecordingPaymentGateway.Configuration.class})
class BookingApiIT {
    private static final AtomicInteger ORIGINS = new AtomicInteger();
    private static final Duration ONE_DAY = Duration.ofDays(1);
    private static final Duration FOUR_HOURS = Duration.ofHours(4);

    @LocalServerPort int port;
    @Autowired GuestDirectory directory;
    @Autowired CodeHasher hasher;
    @Autowired StaffAccountService accounts;
    @Autowired FleetApi fleet;
    @Autowired ApplicationEventPublisher events;
    @Autowired Clock clock;
    @Autowired RecordingPaymentGateway payments;

    @BeforeEach
    void configurePort() {
        RestAssured.port = port;
    }

    private String guestToken(String name) {
        Instant now = clock.instant();
        Stay stay = new Stay(UUID.randomUUID(), "ref-" + UUID.randomUUID(), now.minus(ONE_DAY), now.plus(Duration.ofDays(7)));
        directory.save(stay);
        String code = "CODE-" + UUID.randomUUID();
        directory.save(new Guest(UUID.randomUUID(), stay.id(), name.toLowerCase() + "-" + UUID.randomUUID(), name,
                LocalDate.of(1990, 4, 12), hasher.hash(code), null, null));
        Response csrf = given().get("/api/auth/csrf");
        Response login = given().cookies(csrf.getCookies())
                .header(csrf.jsonPath().getString("headerName"), csrf.jsonPath().getString("token"))
                .header("X-Forwarded-For", "192.0.2." + ORIGINS.incrementAndGet())
                .contentType(ContentType.JSON).body("{\"code\":\"" + code + "\"}").post("/api/auth/guest");
        assertThat(login.statusCode()).as(login.asPrettyString()).isEqualTo(200);
        return login.jsonPath().getString("token");
    }

    private RequestSpecification request(String token, String body) {
        Response csrf = given().get("/api/auth/csrf");
        RequestSpecification spec = given().cookies(csrf.getCookies())
                .header(csrf.jsonPath().getString("headerName"), csrf.jsonPath().getString("token"))
                .contentType(ContentType.JSON).accept(ContentType.JSON);
        if (token != null) {
            spec = spec.header("Authorization", "Bearer " + token);
        }
        return body == null ? spec : spec.body(body);
    }

    private static String scheduledBody(UUID vehicleId, Instant startsAt, String paymentMethod) {
        return "{\"vehicleId\":\"%s\",\"startsAt\":\"%s\",\"paymentMethod\":\"%s\"}".formatted(vehicleId, startsAt, paymentMethod);
    }

    private Instant tomorrow() {
        return clock.instant().plus(ONE_DAY).truncatedTo(java.time.temporal.ChronoUnit.SECONDS);
    }

    private UUID bike() {
        return FleetFixtures.activeVehicle(fleet).id();
    }

    private VehicleView.Status statusInFleet(UUID vehicleId) {
        return fleet.findById(vehicleId).orElseThrow().status();
    }

    private String metricSeries(String name, String... labels) {
        String body = given().get("/actuator/prometheus").then().statusCode(200).extract().asString();
        return body.lines().filter(line -> line.startsWith(name + "{"))
                .filter(line -> java.util.Arrays.stream(labels).allMatch(line::contains))
                .findFirst().orElse("");
    }

    @Test
    void aScheduledBookingIs201ListedInMineAndLeavesTheVehicleAvailable() {
        String marta = guestToken("Marta");
        UUID bike = bike();
        Instant startsAt = tomorrow();

        Response created = request(marta, scheduledBody(bike, startsAt, "tok_visa")).post("/api/bookings");

        assertThat(created.statusCode()).as(created.asPrettyString()).isEqualTo(201);
        assertThat(created.jsonPath().getString("status")).isEqualTo("RESERVED");
        assertThat(created.jsonPath().getString("hubId")).isEqualTo("hotel-alvina-mar");
        assertThat(created.jsonPath().getString("vehicleCode")).isEqualTo(fleet.findById(bike).orElseThrow().code());
        assertThat(Instant.parse(created.jsonPath().getString("startsAt"))).isEqualTo(startsAt);
        assertThat(Instant.parse(created.jsonPath().getString("expiresAt"))).isEqualTo(startsAt.plus(Duration.ofMinutes(15)));
        assertThat(Instant.parse(created.jsonPath().getString("endsAt"))).isEqualTo(startsAt.plus(FOUR_HOURS));
        assertThat(created.jsonPath().getLong("depositCents")).isEqualTo(2500);
        Response mine = request(marta, null).get("/api/bookings/mine");
        assertThat(mine.statusCode()).isEqualTo(200);
        assertThat(mine.jsonPath().getList("id")).containsExactly(created.jsonPath().getString("id"));
        assertThat(statusInFleet(bike)).isEqualTo(VehicleView.Status.AVAILABLE);
    }

    @Test
    void withoutASessionTheAnswerIs401() {
        assertThat(request(null, scheduledBody(bike(), tomorrow(), "tok_visa")).post("/api/bookings").statusCode()).isEqualTo(401);
        assertThat(request(null, null).get("/api/bookings/mine").statusCode()).isEqualTo(401);
        assertThat(request(null, null).delete("/api/bookings/" + UUID.randomUUID()).statusCode()).isEqualTo(401);
    }

    @ParameterizedTest
    @CsvSource({"POST, /api/bookings", "GET, /api/bookings/mine", "DELETE, /api/bookings/00000000-0000-0000-0000-000000000001"})
    void aCoordinatorGets403OnEveryBookingEndpoint(String method, String path) {
        String email = "rui-" + System.nanoTime() + "@marazul.test";
        String password = "pw-" + UUID.randomUUID();
        accounts.create(email, "Rui Sampaio", password, StaffRole.COORDINATOR);
        Response login = request(null, "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}").post("/api/auth/login");
        String body = "POST".equals(method) ? scheduledBody(bike(), tomorrow(), "tok_visa") : null;

        Response response = request(null, body).cookie(IdentityController.AUTH_COOKIE, login.getCookie(IdentityController.AUTH_COOKIE))
                .request(method, path);

        assertThat(response.statusCode()).isEqualTo(403);
        assertThat(response.jsonPath().getString("type")).isEqualTo("urn:marazul:erro:acesso-negado");
    }

    @Test
    void aStartThatIsNotInTheFutureIs400() {
        Response response = request(guestToken("Marta"), scheduledBody(bike(), clock.instant().minusSeconds(1), "tok_visa"))
                .post("/api/bookings");

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(response.jsonPath().getString("type")).isEqualTo("urn:marazul:erro:pedido-invalido");
        assertThat(response.jsonPath().getString("detail")).isEqualTo("A hora de início tem de ser no futuro.");
    }

    @Test
    void anOverlappingBookingIs409WithBr7AndTheBoundaryAt240MinutesIsAccepted() {
        UUID bike = bike();
        Instant startsAt = tomorrow();
        request(guestToken("Marta"), scheduledBody(bike, startsAt, "tok_visa")).post("/api/bookings").then().statusCode(201);

        Response overlapping = request(guestToken("Pedro"), scheduledBody(bike, startsAt.plus(FOUR_HOURS).minusSeconds(60), "tok_visa"))
                .post("/api/bookings");
        Response adjacent = request(guestToken("Pedro"), scheduledBody(bike, startsAt.plus(FOUR_HOURS), "tok_visa"))
                .post("/api/bookings");

        assertThat(overlapping.statusCode()).isEqualTo(409);
        assertThat(overlapping.jsonPath().getString("rule")).isEqualTo("BR7");
        assertThat(overlapping.jsonPath().getString("detail")).isEqualTo("A bicicleta já está reservada nesse período.");
        assertThat(adjacent.statusCode()).isEqualTo(201);
    }

    @Test
    void aDeclinedDepositIs422WithBr9AndLeavesNoReservation() {
        String marta = guestToken("Marta");

        Response response = request(marta, scheduledBody(bike(), tomorrow(), "tok_chargeDeclined")).post("/api/bookings");

        assertThat(response.statusCode()).isEqualTo(422);
        assertThat(response.jsonPath().getString("rule")).isEqualTo("BR9");
        assertThat(request(marta, null).get("/api/bookings/mine").jsonPath().getList("id")).isEmpty();
    }

    @Test
    void aVehicleInMaintenanceIs422WithBr1() {
        UUID bike = bike();
        fleet.sendToMaintenance(bike);

        Response response = request(guestToken("Marta"), scheduledBody(bike, tomorrow(), "tok_visa")).post("/api/bookings");

        assertThat(response.statusCode()).isEqualTo(422);
        assertThat(response.jsonPath().getString("rule")).isEqualTo("BR1");
    }

    @Test
    void aSecondActiveBookingOfTheSameGuestIs422WithBr8() {
        String marta = guestToken("Marta");
        request(marta, scheduledBody(bike(), tomorrow(), "tok_visa")).post("/api/bookings").then().statusCode(201);

        Response second = request(marta, scheduledBody(bike(), tomorrow().plus(ONE_DAY), "tok_visa")).post("/api/bookings");

        assertThat(second.statusCode()).isEqualTo(422);
        assertThat(second.jsonPath().getString("rule")).isEqualTo("BR8");
    }

    @Test
    void theOwnerCancelsAndTheDepositIsReleasedAndTheSlotIsFreeAgain() {
        String marta = guestToken("Marta");
        UUID bike = bike();
        Instant startsAt = tomorrow();
        Response created = request(marta, scheduledBody(bike, startsAt, "tok_visa")).post("/api/bookings");
        String id = created.jsonPath().getString("id");

        Response cancelled = request(marta, null).delete("/api/bookings/" + id);

        assertThat(cancelled.statusCode()).as(cancelled.asPrettyString()).isEqualTo(200);
        assertThat(cancelled.jsonPath().getString("status")).isEqualTo("CANCELLED");
        assertThat(cancelled.jsonPath().getString("cancelledAt")).isNotNull();
        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertThat(payments.released()).isNotEmpty());
        assertThat(request(marta, null).get("/api/bookings/mine").jsonPath().getList("id")).isEmpty();
        assertThat(request(guestToken("Pedro"), scheduledBody(bike, startsAt, "tok_visa")).post("/api/bookings").statusCode())
                .isEqualTo(201);
        assertThat(request(marta, null).delete("/api/bookings/" + id).statusCode()).isEqualTo(422);
    }

    @Test
    void anotherGuestCancelling403AndAnUnknownReservationIs404() {
        String marta = guestToken("Marta");
        String id = request(marta, scheduledBody(bike(), tomorrow(), "tok_visa")).post("/api/bookings").jsonPath().getString("id");

        Response other = request(guestToken("Pedro"), null).delete("/api/bookings/" + id);
        Response unknown = request(marta, null).delete("/api/bookings/" + UUID.randomUUID());

        assertThat(other.statusCode()).isEqualTo(403);
        assertThat(other.jsonPath().getString("detail")).isEqualTo("Esta reserva pertence a outro hóspede.");
        assertThat(unknown.statusCode()).isEqualTo(404);
        assertThat(unknown.jsonPath().getString("type")).isEqualTo("urn:marazul:erro:nao-encontrado");
        assertThat(unknown.jsonPath().getString("detail")).isEqualTo("Reserva não encontrada.");
        assertThat(request(marta, null).get("/api/bookings/mine").jsonPath().getList("id")).containsExactly(id);
    }

    @Test
    void cancellingAnImmediateBookingBeforeTheUnlockFreesTheVehicle() {
        String marta = guestToken("Marta");
        UUID bike = FleetFixtures.availableVehicle(fleet, events, 80);
        Response created = request(marta, "{\"vehicleId\":\"%s\",\"paymentMethod\":\"tok_visa\"}".formatted(bike)).post("/api/bookings");
        assertThat(created.statusCode()).as(created.asPrettyString()).isEqualTo(201);

        Response cancelled = request(marta, null).delete("/api/bookings/" + created.jsonPath().getString("id"));

        assertThat(cancelled.statusCode()).as(cancelled.asPrettyString()).isEqualTo(200);
        assertThat(cancelled.jsonPath().getString("status")).isEqualTo("CANCELLED");
        assertThat(statusInFleet(bike)).isEqualTo(VehicleView.Status.AVAILABLE);
    }

    @Test
    void cancellingAfterTheUnlockIs409AndTheTripGoesOn() {
        String marta = guestToken("Marta");
        UUID bike = FleetFixtures.availableVehicle(fleet, events, 80);
        Response created = request(marta, "{\"vehicleId\":\"%s\",\"paymentMethod\":\"tok_visa\"}".formatted(bike)).post("/api/bookings");
        String id = created.jsonPath().getString("id");
        String guestId = request(marta, null).get("/api/auth/guest/session").jsonPath().getString("guestId");
        Response unlocked = request(marta, "{\"reservationId\":\"%s\",\"guestId\":\"%s\"}".formatted(id, guestId)).post("/api/trips");
        assertThat(unlocked.statusCode()).as(unlocked.asPrettyString()).isEqualTo(201);

        Response cancelled = request(marta, null).delete("/api/bookings/" + id);

        assertThat(cancelled.statusCode()).as(cancelled.asPrettyString()).isEqualTo(409);
        assertThat(cancelled.jsonPath().getString("rule")).isEqualTo("RESERVATION_LIFECYCLE");
        assertThat(statusInFleet(bike)).isEqualTo(VehicleView.Status.IN_USE);
    }

    @Test
    void theVehicleBecomesReservedWhenThePickupWindowOpensAndTheActivationIsCounted() {
        String marta = guestToken("Marta");
        UUID bike = bike();
        request(marta, scheduledBody(bike, clock.instant().plusSeconds(2), "tok_visa")).post("/api/bookings").then().statusCode(201);
        assertThat(statusInFleet(bike)).isEqualTo(VehicleView.Status.AVAILABLE);

        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> assertThat(statusInFleet(bike)).isEqualTo(VehicleView.Status.RESERVED));

        assertThat(metricSeries("marazul_bookings_activations_total", "result=\"reserved\"")).isNotEmpty();
    }

    @Test
    void theBookingMetricsAppearInPrometheusWithLowCardinalityLabels() {
        String marta = guestToken("Marta");
        request(marta, scheduledBody(bike(), tomorrow(), "tok_chargeDeclined")).post("/api/bookings");
        String id = request(marta, scheduledBody(bike(), tomorrow(), "tok_visa")).post("/api/bookings").jsonPath().getString("id");
        request(marta, null).delete("/api/bookings/" + id);

        assertThat(metricSeries("marazul_bookings_total", "kind=\"scheduled\"", "result=\"accepted\"", "rule=\"none\"")).isNotEmpty();
        assertThat(metricSeries("marazul_bookings_total", "kind=\"scheduled\"", "result=\"rejected\"", "rule=\"BR9\"")).isNotEmpty();
        assertThat(metricSeries("marazul_bookings_total", "kind=\"scheduled\"", "result=\"cancelled\"", "rule=\"none\"")).isNotEmpty();
        assertThat(given().get("/actuator/prometheus").asString()).doesNotContain(marta.substring(0, 12));
    }
}
