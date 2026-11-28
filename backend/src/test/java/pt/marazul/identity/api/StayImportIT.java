package pt.marazul.identity.api;

import io.restassured.RestAssured;
import io.restassured.response.Response;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import pt.marazul.identity.application.StaffAccountService;
import pt.marazul.identity.domain.StaffRole;
import pt.marazul.support.TestcontainersConfiguration;

import java.util.List;
import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static pt.marazul.identity.api.StaysTestSupport.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({TestcontainersConfiguration.class, FixedClockConfiguration.class})
class StayImportIT {
    @LocalServerPort
    int port;

    @Autowired
    StaffAccountService accounts;

    @Autowired
    JdbcTemplate jdbc;

    StaffSession admin;

    @BeforeEach
    void setUp() {
        RestAssured.port = port;
        admin = StaffSession.login(accounts, StaffRole.ADMINISTRATOR);
    }

    private String simpleBody(String ref) {
        return body(stay(ref, checkIn(), checkOut(), occupant("marta", yearsAgo(30, 0), false),
                occupant("pedro", yearsAgo(40, 0), false)));
    }

    @Test
    void importsStoresOnlyHashesAndTheCodeLogsIn() {
        String ref = uniqueRef();

        Response response = admin.post(simpleBody(ref));

        response.then().statusCode(200).header("Cache-Control", containsString("no-store"))
                .body("created", equalTo(1)).body("updated", equalTo(0)).body("occupantsRemoved", equalTo(0))
                .body("codes", hasSize(2));
        String marta = codeOf(response, "marta");
        String pedro = codeOf(response, "pedro");
        assertThat(marta).matches("[A-Z2-9]{4}-[A-Z2-9]{4}").isNotEqualTo(pedro);

        List<Map<String, Object>> rows = jdbc.queryForList(
                "select g.* from identity_guest g join identity_stay s on s.id = g.stay_id where s.external_ref = ?", ref);
        assertThat(rows).hasSize(2);
        String plain = marta.replace("-", "");
        rows.forEach(row -> row.values().forEach(value -> {
            String text = String.valueOf(value);
            assertThat(text).doesNotContain(marta).doesNotContain(plain).doesNotContain(pedro);
        }));

        guestLogin(marta).then().statusCode(200).body("name", equalTo("marta"));
        guestLogin(marta.toLowerCase().replace("-", "")).then().statusCode(200);
    }

    @Test
    void reimportUpdatesKeepsCodesAndReturnsNone() {
        String ref = uniqueRef();
        String code = codeOf(admin.post(simpleBody(ref)), "marta");

        admin.post(simpleBody(ref)).then().statusCode(200).body("created", equalTo(0)).body("updated", equalTo(1))
                .body("codes", hasSize(0));

        assertThat(login(code)).isNotBlank();
    }

    @Test
    void resetCodeInvalidatesTheOldOne() {
        String ref = uniqueRef();
        String old = codeOf(admin.post(simpleBody(ref)), "marta");
        Response reset = admin.post(body(stay(ref, checkIn(), checkOut(), occupant("marta", yearsAgo(30, 0), true),
                occupant("pedro", yearsAgo(40, 0), false))));

        reset.then().statusCode(200).body("codes", hasSize(1));
        guestLogin(old).then().statusCode(401);
        assertThat(login(codeOf(reset, "marta"))).isNotBlank();
    }

    @Test
    void removedOccupantCannotLogIn() {
        String ref = uniqueRef();
        String pedro = codeOf(admin.post(simpleBody(ref)), "pedro");

        admin.post(body(stay(ref, checkIn(), checkOut(), occupant("marta", yearsAgo(30, 0), false))))
                .then().statusCode(200).body("occupantsRemoved", equalTo(1));

        guestLogin(pedro).then().statusCode(401);
    }

    @Test
    void rejectedFileReturnsEveryErrorAndSavesNothing() {
        String good = uniqueRef();
        String bad = uniqueRef();
        String body = body(
                stay(good, checkIn(), checkOut(), occupant("marta", yearsAgo(30, 0), false)),
                stay(bad, checkOut(), checkIn(), occupant("x", yearsAgo(-1, 0), false)));

        admin.post(body).then().statusCode(422).body("title", equalTo("Importação recusada"))
                .body("rule", nullValue()).body("errors", hasSize(2))
                .body("errors[0].index", equalTo(1)).body("errors[0].externalRef", equalTo(bad))
                .body("errors[0].field", equalTo("checkOut"));

        Integer count = jdbc.queryForObject("select count(*) from identity_stay where external_ref in (?, ?)",
                Integer.class, good, bad);
        assertThat(count).isZero();
    }

    @Test
    void dateWithoutOffsetIs400WithTheStayIndex() {
        String body = "{\"stays\":[{\"externalRef\":\"%s\",\"checkIn\":\"2026-12-01T15:00:00\",\"checkOut\":\"2026-12-05T11:00:00Z\",\"occupants\":[]}]}"
                .formatted(uniqueRef());

        admin.post(body).then().statusCode(400).body("title", equalTo("Pedido inválido"))
                .body("errors", hasSize(1)).body("errors[0].index", equalTo(0)).body("errors[0].field", equalTo("checkIn"));
    }

    @Test
    void missingFieldIs400WithIndexAndExternalRef() {
        String ref = uniqueRef();
        String body = "{\"stays\":[{\"externalRef\":\"%s\",\"checkIn\":\"2026-12-01T15:00:00Z\",\"occupants\":[]}]}".formatted(ref);

        admin.post(body).then().statusCode(400).body("errors[0].index", equalTo(0))
                .body("errors[0].externalRef", equalTo(ref)).body("errors[0].field", equalTo("checkOut"));
    }

    @Test
    void malformedJsonIs400WithoutIndex() {
        admin.post("{nao é json").then().statusCode(400).body("errors", hasSize(1)).body("errors[0].index", nullValue());
    }

    @Test
    void withoutSessionIs401AndNothingIsImported() {
        String ref = uniqueRef();
        StaffSession.anonymous().post(simpleBody(ref)).then().statusCode(401)
                .body("title", equalTo("Não autenticado"));
        assertThat(jdbc.queryForObject("select count(*) from identity_stay where external_ref = ?", Integer.class, ref))
                .isZero();
    }

    @Test
    void nonAdministratorStaffIs403() {
        String ref = uniqueRef();
        for (StaffRole role : new StaffRole[] {StaffRole.TECHNICIAN, StaffRole.COORDINATOR}) {
            StaffSession.login(accounts, role).post(simpleBody(ref)).then().statusCode(403)
                    .body("title", equalTo("Acesso negado"));
        }
        assertThat(jdbc.queryForObject("select count(*) from identity_stay where external_ref = ?", Integer.class, ref))
                .isZero();
    }

    @Test
    void administratorWithoutCsrfTokenIs403() {
        given().cookie(IdentityController.AUTH_COOKIE, admin.sessionCookie()).contentType("application/json")
                .body(simpleBody(uniqueRef())).post("/api/stays").then().statusCode(403);
    }

    @Test
    void guestBearerTokenDoesNotOpenTheStaffImport() {
        String token = login(codeOf(admin.post(simpleBody(uniqueRef())), "marta"));
        Response csrf = given().get("/api/auth/csrf");
        given().cookies(csrf.getCookies())
                .header(csrf.jsonPath().getString("headerName"), csrf.jsonPath().getString("token"))
                .header("Authorization", "Bearer " + token).contentType("application/json")
                .body(simpleBody(uniqueRef())).post("/api/stays").then().statusCode(401);
    }

    @Test
    void resetCodeIsOptional() {
        String body = "{\"stays\":[{\"externalRef\":\"%s\",\"checkIn\":\"%s\",\"checkOut\":\"%s\",\"occupants\":[{\"ref\":\"a\",\"name\":\"A\",\"birthDate\":\"1990-01-01\"}]}]}"
                .formatted(uniqueRef(), checkIn(), checkOut());

        admin.post(body).then().statusCode(200).body("codes", hasSize(1));
    }

    @Test
    void oversizedNameIs400WithIndexAndField() {
        String ref = uniqueRef();
        admin.post(body(stay(ref, checkIn(), checkOut(), occupant("m", yearsAgo(30, 0), false).replace("\"name\":\"m\"",
                "\"name\":\"" + "x".repeat(201) + "\""))))
                .then().statusCode(400).body("errors[0].index", equalTo(0)).body("errors[0].externalRef", equalTo(ref))
                .body("errors[0].field", equalTo("occupants[0].name"));
    }

    @Test
    void emptyStaysIs422() {
        admin.post("{\"stays\":[]}").then().statusCode(422).body("errors", hasSize(1));
    }
}
