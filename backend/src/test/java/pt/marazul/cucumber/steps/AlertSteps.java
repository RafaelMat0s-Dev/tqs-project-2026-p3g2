package pt.marazul.cucumber.steps;

import io.cucumber.java.Before;
import io.cucumber.java.pt.Dado;
import io.cucumber.java.pt.Quando;
import io.cucumber.java.pt.Então;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import org.springframework.jdbc.core.JdbcTemplate;
import pt.marazul.identity.api.IdentityController;
import pt.marazul.telemetry.application.AlertRepository;
import pt.marazul.telemetry.domain.Alert;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

public class AlertSteps {
    private static final Map<String, String> HUB_IDS = Map.of("São Brás", "sao-bras");

    private final ApiSteps api;
    private final AlertRepository alerts;
    private final JdbcTemplate jdbc;
    private final Clock clock;
    private UUID alertId;

    public AlertSteps(ApiSteps api, AlertRepository alerts, JdbcTemplate jdbc, Clock clock) {
        this.api = api;
        this.alerts = alerts;
        this.jdbc = jdbc;
        this.clock = clock;
    }

    // o contexto Spring é partilhado: cada cenário parte da B-17 sem alertas
    @Before
    public void clearAlerts() {
        jdbc.update("delete from telemetry_alert where vehicle_code = 'B-17'");
    }

    @Dado("um alerta aberto da bicicleta {string}")
    public void openAlert(String code) {
        alertId = alerts.openIfNone(Alert.open(UUID.randomUUID(), code, "sao-bras", clock.instant().minusSeconds(1)))
                .orElseThrow().id();
    }

    @Quando("o Rui confirma o alerta")
    public void ruiAcknowledges() {
        acknowledge();
    }

    @Quando("a Nídia confirma o alerta")
    public void nidiaAcknowledges() {
        acknowledge();
    }

    @Então("em menos de 5 segundos a lista de alertas mostra um alerta crítico da bicicleta {string} no hub {string}")
    public void listShowsCriticalAlert(String code, String hub) {
        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> assertThat(alertsOf(code)).anySatisfy(a -> {
            assertThat(a).containsEntry("severity", "CRITICAL");
            assertThat(a).containsEntry("hubId", HUB_IDS.get(hub));
        }));
    }

    @Então("o alerta já não aparece na lista de alertas abertos")
    public void alertIsNotListed() {
        assertThat(list().jsonPath().getList("id")).doesNotContain(alertId.toString());
    }

    @Então("o alerta fica registado como confirmado pelo Rui")
    public void alertIsAcknowledgedByRui() {
        assertThat(api.lastResponse().jsonPath().getString("acknowledgedBy")).startsWith("rui-");
        assertThat(alerts.findById(alertId).orElseThrow().acknowledgedBy()).startsWith("rui-");
    }

    @Então("a lista de alertas tem um único alerta da bicicleta {string}")
    public void listHasSingleAlert(String code) {
        assertThat(alertsOf(code)).hasSize(1);
    }

    private void acknowledge() {
        Response csrf = given().get("/api/auth/csrf");
        api.respondWith(given().cookies(csrf.getCookies()).cookie(IdentityController.AUTH_COOKIE, api.sessionCookie())
                .header(csrf.jsonPath().getString("headerName"), csrf.jsonPath().getString("token"))
                .accept(ContentType.JSON).patch("/api/alerts/" + alertId + "/ack"));
    }

    private Response list() {
        Response response = given().cookie(IdentityController.AUTH_COOKIE, api.sessionCookie())
                .accept(ContentType.JSON).get("/api/alerts");
        assertThat(response.statusCode()).as(response.asString()).isEqualTo(200);
        return response;
    }

    private List<Map<String, Object>> alertsOf(String code) {
        return list().jsonPath().getList("findAll { it.vehicleCode == '" + code + "' }");
    }
}
