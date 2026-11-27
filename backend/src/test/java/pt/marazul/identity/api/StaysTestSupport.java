package pt.marazul.identity.api;

import io.restassured.response.Response;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static io.restassured.RestAssured.given;

final class StaysTestSupport {
    static final String KEY = "dev-only-stays-import-key";

    private StaysTestSupport() { }

    static String uniqueRef() {
        return "IT-" + UUID.randomUUID();
    }

    static Instant checkIn() {
        return Instant.now().minus(1, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS);
    }

    static Instant checkOut() {
        return Instant.now().plus(5, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS);
    }

    static LocalDate yearsAgo(int years, int extraMonths) {
        return LocalDate.now(ZoneOffset.UTC).minusYears(years).minusMonths(extraMonths);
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

    static Response post(String body) {
        return given().header("X-Admin-Key", KEY).contentType("application/json").body(body).post("/api/stays");
    }

    static String codeOf(Response response, String ref) {
        return response.jsonPath().getString("codes.find { it.ref == '" + ref + "' }.code");
    }

    static String login(String code) {
        return given().contentType("application/json").body("{\"code\":\"%s\"}".formatted(code))
                .post("/api/auth/guest").then().statusCode(200).extract().path("token");
    }
}
