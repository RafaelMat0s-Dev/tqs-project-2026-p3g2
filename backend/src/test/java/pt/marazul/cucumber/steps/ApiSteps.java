
package pt.marazul.cucumber.steps;

import static org.assertj.core.api.Assertions.assertThat;
import org.springframework.boot.test.web.server.LocalServerPort;

import io.cucumber.java.Before;
import io.cucumber.java.pt.Entao;
import io.cucumber.java.pt.Quando;
import io.restassured.RestAssured;
import static io.restassured.RestAssured.given;
import io.restassured.http.ContentType;
import io.restassured.response.Response;

public class ApiSteps {

    private final int port;
    private Response response;
    private String sessionCookie;

    public ApiSteps(@LocalServerPort int port) {
        this.port = port;
    }

    @Before
    public void configureRestAssured() {
        RestAssured.port = port;
        sessionCookie = null;
    }

    public void login(String email, String password) {
        Response csrf = given().get("/api/auth/csrf");

        response = given()
                .cookies(csrf.getCookies())
                .header(csrf.jsonPath().getString("headerName"),
                        csrf.jsonPath().getString("token"))
                .contentType(ContentType.JSON)
                .body("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}")
                .post("/api/auth/login");

        assertThat(response.statusCode())
                .as(response.asPrettyString())
                .isEqualTo(200);

        sessionCookie = response.getCookie("marazul_session");
        assertThat(sessionCookie).isNotBlank();
    }

    @Quando("consulto {string}")
    public void consulto(String path) {
        response = given()
                .accept("application/json, text/plain;q=0.9")
                .get(path);
    }

    @Quando("envio para {string} o pedido:")
    public void envioOPedido(String path, String body) {
        sendWithCsrf(path, body, "POST");
    }

    @Quando("envio um PUT para {string} com o pedido:")
    public void envioUmPut(String path, String body) {
        sendWithCsrf(path, body, "PUT");
    }

    private void sendWithCsrf(String path, String body, String method) {
        var request = given().contentType(ContentType.JSON)
                .accept(ContentType.JSON)
                .body(body);

        if (sessionCookie != null) {
            Response csrf = given()
                    .cookie("marazul_session", sessionCookie)
                    .get("/api/auth/csrf");

            request.cookies(csrf.getCookies())
                    .header(csrf.jsonPath().getString("headerName"),
                            csrf.jsonPath().getString("token"))
                    .cookie("marazul_session", sessionCookie);
        } else {
            Response csrf = given().get("/api/auth/csrf");

            request.cookies(csrf.getCookies())
                    .header(csrf.jsonPath().getString("headerName"),
                            csrf.jsonPath().getString("token"));
        }

        response = "PUT".equals(method)
                ? request.put(path)
                : request.post(path);
    }

    @Entao("a resposta tem o estado {int}")
    public void aRespostaTemOEstado(int status) {
        assertThat(response.statusCode())
                .as(response.asPrettyString())
                .isEqualTo(status);
    }

    @Entao("o campo {string} da resposta é {string}")
    public void oCampoDaRespostaE(String field, String expected) {
        assertThat(response.jsonPath().getString(field))
                .isEqualTo(expected);
    }

    public Response lastResponse() {
        return response;
    }

    public String sessionCookie() {
        return sessionCookie;
    }

    public void clearSession() {
        sessionCookie = null;
    }
}
