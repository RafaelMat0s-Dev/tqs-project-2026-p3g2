package pt.marazul.identity.api;

import io.restassured.RestAssured;
import io.restassured.response.Response;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import pt.marazul.identity.application.StaffAccountService;
import pt.marazul.identity.domain.StaffRole;
import pt.marazul.support.TestcontainersConfiguration;

import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.hasKey;
import static pt.marazul.identity.api.StaysTestSupport.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({TestcontainersConfiguration.class, FixedClockConfiguration.class})
class GuestAuthorizationIT {
    @LocalServerPort
    int port;

    @Autowired
    StaffAccountService accounts;

    StaffSession admin;

    @BeforeEach
    void setUp() {
        RestAssured.port = port;
        admin = StaffSession.login(accounts, StaffRole.ADMINISTRATOR);
    }

    private Response family(String ref) {
        return admin.post(body(stay(ref, checkIn(), checkOut(),
                occupant("marta", yearsAgo(35, 0), false),
                occupant("duarte", yearsAgo(16, 1), false),
                occupant("ines", yearsAgo(12, 0), false),
                occupant("tomas", yearsAgo(18, 1), false))));
    }

    private String minorId(String token, String name) {
        return given().header("Authorization", "Bearer " + token).get("/api/guests/me/stay")
                .then().statusCode(200).extract().path("occupants.find { it.name == '" + name + "' }.id");
    }

    @Test
    void myStayListsOccupantsWithFlagsAndNoBirthDate() {
        Response imported = family(uniqueRef());
        String token = login(codeOf(imported, "marta"));

        given().header("Authorization", "Bearer " + token).get("/api/guests/me/stay").then().statusCode(200)
                .body("me.adult", equalTo(true)).body("occupants", hasSize(4))
                .body("occupants.find { it.name == 'duarte' }.canBeAuthorized", equalTo(true))
                .body("occupants.find { it.name == 'duarte' }.minor", equalTo(true))
                .body("occupants.find { it.name == 'duarte' }.authorized", equalTo(false))
                .body("occupants.find { it.name == 'ines' }.tooYoung", equalTo(true))
                .body("occupants.find { it.name == 'tomas' }.minor", equalTo(false))
                .body("occupants[0]", not(hasKey("birthDate")));
    }

    @Test
    void authorizeIsIdempotentAndRevokeReturns204() {
        String token = login(codeOf(family(uniqueRef()), "marta"));
        String duarte = minorId(token, "duarte");

        for (int i = 0; i < 2; i++) {
            asGuest(token).post("/api/guests/" + duarte + "/authorization")
                    .then().statusCode(200).body("id", equalTo(duarte)).body("authorized", equalTo(true));
        }
        asGuest(token).delete("/api/guests/" + duarte + "/authorization")
                .then().statusCode(204);
        given().header("Authorization", "Bearer " + token).get("/api/guests/me/stay").then()
                .body("occupants.find { it.name == 'duarte' }.authorized", equalTo(false));
    }

    @Test
    void tooYoungAndAdultTargetsAreBr14() {
        String token = login(codeOf(family(uniqueRef()), "marta"));
        for (String name : new String[] {"ines", "tomas"}) {
            asGuest(token)
                    .post("/api/guests/" + minorId(token, name) + "/authorization")
                    .then().statusCode(422).body("rule", equalTo("BR14"));
        }
    }

    @Test
    void minorCannotAuthorizeAndAdultOfAnotherStayIsBr14() {
        Response first = family(uniqueRef());
        Response second = family(uniqueRef());
        String martaToken = login(codeOf(first, "marta"));
        String duarte = minorId(martaToken, "duarte");
        String otherMarta = login(codeOf(second, "marta"));

        asGuest(otherMarta).post("/api/guests/" + duarte + "/authorization")
                .then().statusCode(422).body("rule", equalTo("BR14"));
        asGuest(login(codeOf(first, "duarte")))
                .post("/api/guests/" + duarte + "/authorization").then().statusCode(422).body("rule", equalTo("BR14"));
    }

    @Test
    void unknownMinorIs404() {
        String token = login(codeOf(family(uniqueRef()), "marta"));
        asGuest(token).post("/api/guests/" + UUID.randomUUID() + "/authorization")
                .then().statusCode(404);
        asGuest(token).delete("/api/guests/" + UUID.randomUUID() + "/authorization")
                .then().statusCode(404);
    }

    @Test
    void removedMinorIs404() {
        String ref = uniqueRef();
        String token = login(codeOf(family(ref), "marta"));
        String duarte = minorId(token, "duarte");
        admin.post(body(stay(ref, checkIn(), checkOut(), occupant("marta", yearsAgo(35, 0), false))));

        asGuest(token).post("/api/guests/" + duarte + "/authorization")
                .then().statusCode(404);
    }

    @Test
    void removedCallerIs401NotFound() {
        String ref = uniqueRef();
        String token = login(codeOf(family(ref), "marta"));
        String duarte = minorId(token, "duarte");
        admin.post(body(stay(ref, checkIn(), checkOut(), occupant("duarte", yearsAgo(16, 1), false))));

        asGuest(token).post("/api/guests/" + duarte + "/authorization")
                .then().statusCode(401);
        asGuest(token).delete("/api/guests/" + duarte + "/authorization")
                .then().statusCode(401);
    }

    @Test
    void withoutOrWithInvalidBearerIs401() {
        UUID id = UUID.randomUUID();
        given().get("/api/guests/me/stay").then().statusCode(401);
        given().header("Authorization", "Bearer lixo").get("/api/guests/me/stay").then().statusCode(401);
        withCsrf().post("/api/guests/" + id + "/authorization").then().statusCode(401);
        withCsrf().delete("/api/guests/" + id + "/authorization").then().statusCode(401);
    }

    @Test
    void guestChangesNeedTheCsrfTokenLikeEveryOtherChange() {
        String token = login(codeOf(family(uniqueRef()), "marta"));
        String duarte = minorId(token, "duarte");

        given().header("Authorization", "Bearer " + token).post("/api/guests/" + duarte + "/authorization")
                .then().statusCode(403);
        asGuest(token).post("/api/guests/" + duarte + "/authorization")
                .then().statusCode(200).body("authorized", equalTo(true));
    }
}
