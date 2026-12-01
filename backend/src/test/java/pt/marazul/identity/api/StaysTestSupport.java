package pt.marazul.identity.api;

import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;
import pt.marazul.identity.application.StaffAccountService;
import pt.marazul.identity.domain.StaffRole;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static io.restassured.RestAssured.given;

final class StaysTestSupport {
    static final String PASSWORD = "uma-palavra-passe-segura";
    static final Instant NOW = Instant.parse("2026-06-15T12:00:00Z");

    private StaysTestSupport() { }

    static String uniqueRef() {
        return "IT-" + UUID.randomUUID();
    }

    static Instant checkIn() {
        return NOW.minus(1, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS);
    }

    static Instant checkOut() {
        return NOW.plus(5, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS);
    }

    static LocalDate yearsAgo(int years, int extraMonths) {
        return LocalDate.ofInstant(NOW, ZoneOffset.UTC).minusYears(years).minusMonths(extraMonths);
    }

    static String occupant(String ref, LocalDate birth, boolean reset) {
        return "{\"ref\":\"%s\",\"name\":\"%s\",\"birthDate\":\"%s\",\"resetCode\":%s}".formatted(ref, ref, birth, reset);
    }

    static String stay(String externalRef, Instant in, Instant out, String... occupants) {
        return "{\"externalRef\":\"%s\",\"checkIn\":\"%s\",\"checkOut\":\"%s\",\"occupants\":[%s]}"
                .formatted(externalRef, in, out, String.join(",", occupants));
    }

    static String body(String... stays) {
        return "{\"stays\":[" + String.join(",", stays) + "]}";
    }

    record StaffSession(String sessionCookie) {
        static StaffSession login(StaffAccountService accounts, StaffRole role) {
            String email = role.name().toLowerCase() + "-" + UUID.randomUUID() + "@marazul.test";
            accounts.create(email, "Sofia Teste", PASSWORD, role);
            Response csrf = given().get("/api/auth/csrf");
            Response login = given().cookies(csrf.getCookies())
                    .header(csrf.jsonPath().getString("headerName"), csrf.jsonPath().getString("token"))
                    .contentType("application/json")
                    .body("{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}")
                    .post("/api/auth/login");
            login.then().statusCode(200);
            return new StaffSession(login.getCookie(IdentityController.AUTH_COOKIE));
        }

        static StaffSession anonymous() {
            return new StaffSession(null);
        }

        Response post(String body) {
            Response csrf = given().get("/api/auth/csrf");
            var request = given().cookies(csrf.getCookies())
                    .header(csrf.jsonPath().getString("headerName"), csrf.jsonPath().getString("token"));
            if (sessionCookie != null) {
                request = request.cookie(IdentityController.AUTH_COOKIE, sessionCookie);
            }
            return request.contentType("application/json").body(body).post("/api/stays");
        }
    }

    static String codeOf(Response response, String ref) {
        return response.jsonPath().getString("codes.find { it.ref == '" + ref + "' }.code");
    }

    static RequestSpecification withCsrf() {
        Response csrf = given().get("/api/auth/csrf");
        return given().cookies(csrf.getCookies())
                .header(csrf.jsonPath().getString("headerName"), csrf.jsonPath().getString("token"));
    }

    static RequestSpecification asGuest(String token) {
        return withCsrf().header("Authorization", "Bearer " + token);
    }

    static Response guestLogin(String code) {
        Response csrf = given().get("/api/auth/csrf");
        return given().cookies(csrf.getCookies())
                .header(csrf.jsonPath().getString("headerName"), csrf.jsonPath().getString("token"))
                .contentType("application/json").body("{\"code\":\"%s\"}".formatted(code)).post("/api/auth/guest");
    }

    static String login(String code) {
        return guestLogin(code).then().statusCode(200).extract().path("token");
    }
}
