package pt.marazul.identity.api;

import io.restassured.RestAssured;
import io.restassured.http.ContentType;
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

import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
class CsrfTokenAfterLoginIT {
    private static final String PASSWORD = "uma-palavra-passe-segura";
    private static final String XSRF_COOKIE = "XSRF-TOKEN";
    private static final String XSRF_HEADER = "X-XSRF-TOKEN";

    @LocalServerPort
    int port;

    @Autowired
    StaffAccountService accounts;

    @BeforeEach
    void setUp() {
        RestAssured.port = port;
    }

    @Test
    void theCsrfTokenObtainedBeforeLoginKeepsWorkingAfterAnAuthenticatedRequest() {
        String email = "sofia-" + System.nanoTime() + "@marazul.test";
        accounts.create(email, "Sofia", PASSWORD, StaffRole.ADMINISTRATOR);
        Response csrf = given().get("/api/auth/csrf");
        String token = csrf.jsonPath().getString("token");

        String session = given().cookie(XSRF_COOKIE, token).header(XSRF_HEADER, token)
                .contentType(ContentType.JSON)
                .body("{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}")
                .post("/api/auth/login")
                .then().statusCode(200)
                .extract().cookie(IdentityController.AUTH_COOKIE);
        Map<String, String> cookies = Map.of(IdentityController.AUTH_COOKIE, session, XSRF_COOKIE, token);

        Response authenticatedRead = given().cookies(cookies).get("/api/vehicles");

        assertThat(authenticatedRead.statusCode()).isEqualTo(200);
        assertThat(authenticatedRead.getDetailedCookies().hasCookieWithName(XSRF_COOKIE))
                .as("um pedido autenticado não deve apagar nem trocar o cookie do CSRF")
                .isFalse();

        given().cookies(cookies).header(XSRF_HEADER, token)
                .contentType(ContentType.JSON)
                .body("{\"email\":\"nidia-" + System.nanoTime() + "@marazul.test\",\"displayName\":\"Nídia\","
                        + "\"password\":\"" + PASSWORD + "\",\"role\":\"TECHNICIAN\"}")
                .post("/api/auth/staff")
                .then().statusCode(201);
    }
}
