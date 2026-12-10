package pt.marazul.contract;

import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import pt.marazul.cucumber.MutableClock;
import pt.marazul.fleet.api.FleetApi;
import pt.marazul.identity.api.IdentityController;
import pt.marazul.identity.application.CodeHasher;
import pt.marazul.identity.application.GuestDirectory;
import pt.marazul.identity.application.StaffAccountService;
import pt.marazul.identity.domain.Guest;
import pt.marazul.identity.domain.StaffRole;
import pt.marazul.identity.domain.Stay;
import pt.marazul.network.application.LocationService;
import pt.marazul.network.domain.Location;
import pt.marazul.shared.infrastructure.ClockConfiguration;
import pt.marazul.support.FleetFixtures;
import pt.marazul.support.RecordingPaymentGateway;
import pt.marazul.support.TestcontainersConfiguration;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"marazul.booking.activation-interval=1h", "marazul.trip.expiry-interval=1h"})
@Import({TestcontainersConfiguration.class, RecordingPaymentGateway.Configuration.class,
        UsageRulesIT.ClockConfig.class})
class UsageRulesIT {
    private static final AtomicInteger ORIGINS = new AtomicInteger();

    @TestConfiguration(proxyBeanMethods = false)
    static class ClockConfig {
        @Bean
        @Primary
        MutableClock testClock() {
            return new MutableClock(Instant.parse("2026-11-05T10:00:00Z"), ClockConfiguration.OPERATING_ZONE);
        }
    }

    @LocalServerPort
    int port;
    @Autowired
    MutableClock clock;
    @Autowired
    StaffAccountService accounts;
    @Autowired
    GuestDirectory directory;
    @Autowired
    CodeHasher hasher;
    @Autowired
    FleetApi fleet;
    @Autowired
    ApplicationEventPublisher events;
    @Autowired
    LocationService locations;

    @BeforeEach
    void configurePort() {
        RestAssured.port = port;
    }

    private Map<String, String> loginStaff(String name, StaffRole role) {
        String email = name.toLowerCase() + "-" + UUID.randomUUID() + "@marazul.test";
        String password = "uma-palavra-passe-segura";
        accounts.create(email, name, password, role);
        Response csrf = given().get("/api/auth/csrf");
        Response login = given().cookies(csrf.getCookies())
                .header(csrf.jsonPath().getString("headerName"), csrf.jsonPath().getString("token"))
                .contentType(ContentType.JSON)
                .body("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}")
                .post("/api/auth/login");
        assertThat(login.statusCode()).isEqualTo(200);
        return Map.of(IdentityController.AUTH_COOKIE, login.getCookie(IdentityController.AUTH_COOKIE));
    }

    private String guestToken(String name) {
        Instant now = clock.instant();
        Stay stay = new Stay(UUID.randomUUID(), "ref-" + UUID.randomUUID(),
                now.minus(Duration.ofDays(1)), now.plus(Duration.ofDays(14)));
        directory.save(stay);
        String code = "CODE-" + UUID.randomUUID();
        directory.save(new Guest(UUID.randomUUID(), stay.id(), name.toLowerCase() + "-" + UUID.randomUUID(), name,
                LocalDate.of(1990, 4, 12), hasher.hash(code), null, null));
        Response csrf = given().get("/api/auth/csrf");
        Response login = given().cookies(csrf.getCookies())
                .header(csrf.jsonPath().getString("headerName"), csrf.jsonPath().getString("token"))
                .header("X-Forwarded-For", "192.0.2." + ORIGINS.incrementAndGet())
                .contentType(ContentType.JSON).body("{\"code\":\"" + code + "\"}").post("/api/auth/guest");
        assertThat(login.statusCode()).isEqualTo(200);
        return login.jsonPath().getString("token");
    }

    private RequestSpecification staffRequest(Map<String, String> cookies, String body) {
        Response csrf = given().get("/api/auth/csrf");
        return given().cookies(csrf.getCookies()).cookies(cookies)
                .header(csrf.jsonPath().getString("headerName"), csrf.jsonPath().getString("token"))
                .contentType(ContentType.JSON).accept(ContentType.JSON).body(body);
    }

    private Response createBooking(String guestToken, UUID vehicleId) {
        Response csrf = given().get("/api/auth/csrf");
        return given().cookies(csrf.getCookies())
                .header(csrf.jsonPath().getString("headerName"), csrf.jsonPath().getString("token"))
                .header("Authorization", "Bearer " + guestToken)
                .contentType(ContentType.JSON).accept(ContentType.JSON)
                .body("{\"vehicleId\":\"" + vehicleId + "\",\"paymentMethod\":\"tok_visa\"}")
                .post("/api/bookings");
    }

    private void registerParkedBike(String hubCode) {
        for (int n = 10; n < 1000; n++) {
            String code = "B-" + n;
            if (fleet.findByCode(code).isEmpty()) {
                fleet.activate(fleet.register(code, "E_BIKE", hubCode).id());
                return;
            }
        }
        throw new IllegalStateException("sem código B-xx livre");
    }

    @Test
    void usageRulesEditsApplyOnlyToNewBookingsRejectInvalidValuesAndTrackHistoryWithAuthors() {
        Map<String, String> helena = loginStaff("Helena", StaffRole.CLIENT_MANAGER);
        Map<String, String> rui = loginStaff("Rui", StaffRole.COORDINATOR);

        // AC1: Existing confirmed booking keeps 240 min while subsequent bookings get 180 min
        String marta = guestToken("Marta");
        UUID bike1 = FleetFixtures.availableVehicle(fleet, events, 80);
        Response existingBooking = createBooking(marta, bike1);
        assertThat(existingBooking.statusCode()).isEqualTo(201);
        String existingId = existingBooking.jsonPath().getString("id");
        assertThat(Duration.between(
                Instant.parse(existingBooking.jsonPath().getString("startsAt")),
                Instant.parse(existingBooking.jsonPath().getString("endsAt"))).toMinutes()).isEqualTo(240);

        clock.set(Instant.parse("2026-11-05T11:00:00Z"));
        Response firstEdit = staffRequest(helena,
                "{\"maxDurationMinutes\":180,\"minimumAge\":16,\"adultAge\":18}")
                .patch("/api/contract/usage-rules");
        assertThat(firstEdit.statusCode()).isEqualTo(201);
        assertThat(firstEdit.jsonPath().getInt("version")).isEqualTo(2);

        Response existingReloaded = given().header("Authorization", "Bearer " + marta)
                .get("/api/bookings/" + existingId);
        assertThat(existingReloaded.statusCode()).isEqualTo(200);
        assertThat(Duration.between(
                Instant.parse(existingReloaded.jsonPath().getString("startsAt")),
                Instant.parse(existingReloaded.jsonPath().getString("endsAt"))).toMinutes()).isEqualTo(240);

        String pedro = guestToken("Pedro");
        UUID bike2 = FleetFixtures.availableVehicle(fleet, events, 80);
        Response newBooking = createBooking(pedro, bike2);
        assertThat(newBooking.statusCode()).isEqualTo(201);
        assertThat(Duration.between(
                Instant.parse(newBooking.jsonPath().getString("startsAt")),
                Instant.parse(newBooking.jsonPath().getString("endsAt"))).toMinutes()).isEqualTo(180);

        // AC2: maxDurationMinutes = 500 -> 422 with BR11
        Response invalidDuration = staffRequest(helena,
                "{\"maxDurationMinutes\":500,\"minimumAge\":16,\"adultAge\":18}")
                .patch("/api/contract/usage-rules");
        assertThat(invalidDuration.statusCode()).isEqualTo(422);
        assertThat(invalidDuration.jsonPath().getString("rule")).isEqualTo("BR11");

        // AC3: Hub with 10 parked vehicles -> reducing to 8 gives 422 BR12, 10 succeeds, coordinator gets 403
        String hubCode = "hub-" + UUID.randomUUID().toString().substring(0, 8);
        locations.register(Location.hub(hubCode, "Hub Teste", 32.65, -16.91, 12));
        for (int i = 0; i < 10; i++) {
            registerParkedBike(hubCode);
        }
        Response forbiddenCapacity = staffRequest(rui, "{\"docks\":10}")
                .patch("/api/hubs/" + hubCode + "/capacity");
        assertThat(forbiddenCapacity.statusCode()).isEqualTo(403);

        Response tooSmallCapacity = staffRequest(helena, "{\"docks\":8}")
                .patch("/api/hubs/" + hubCode + "/capacity");
        assertThat(tooSmallCapacity.statusCode()).isEqualTo(422);
        assertThat(tooSmallCapacity.jsonPath().getString("rule")).isEqualTo("BR12");

        Response validCapacity = staffRequest(helena, "{\"docks\":10}")
                .patch("/api/hubs/" + hubCode + "/capacity");
        assertThat(validCapacity.statusCode()).isEqualTo(200);
        assertThat(validCapacity.jsonPath().getInt("docks")).isEqualTo(10);
        assertThat(validCapacity.jsonPath().getInt("freeDocks")).isZero();

        // AC4: Two more November edits -> 3 edits visible in history with date, author, and changed values
        clock.set(Instant.parse("2026-11-15T11:30:00Z"));
        assertThat(staffRequest(helena, "{\"maxDurationMinutes\":180,\"minimumAge\":15,\"adultAge\":18}")
                .patch("/api/contract/usage-rules").statusCode()).isEqualTo(201);

        clock.set(Instant.parse("2026-11-22T14:15:00Z"));
        assertThat(staffRequest(helena,
                "{\"maxDurationMinutes\":210,\"minimumAge\":15,\"adultAge\":19,\"returnDeadline\":\"19:00\",\"roundTripSpeedKmh\":20}")
                .patch("/api/contract/usage-rules").statusCode()).isEqualTo(201);

        Response history = given().cookies(helena).get("/api/contract/versions");
        assertThat(history.statusCode()).isEqualTo(200);
        assertThat(history.jsonPath().getList("version", Integer.class)).containsExactly(4, 3, 2, 1);
        assertThat(history.jsonPath().getString("[0].author")).startsWith("helena-");
        assertThat(Instant.parse(history.jsonPath().getString("[0].publishedAt")))
                .isEqualTo(Instant.parse("2026-11-22T14:15:00Z"));
        assertThat(history.jsonPath().getList("[0].changes.field", String.class))
                .containsExactly("maxDurationMinutes", "adultAge", "returnDeadline", "roundTripSpeedKmh");
        assertThat(history.jsonPath().getString("[2].changes[0].field")).isEqualTo("maxDurationMinutes");
        assertThat(history.jsonPath().getString("[2].changes[0].previousValue")).isEqualTo("240");
        assertThat(history.jsonPath().getString("[2].changes[0].newValue")).isEqualTo("180");
        assertThat(history.jsonPath().getList("[3].changes")).isEmpty();
    }
}
