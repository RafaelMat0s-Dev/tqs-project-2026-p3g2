package pt.marazul.telemetry.infrastructure;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import io.restassured.RestAssured;
import io.restassured.response.Response;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.eclipse.paho.client.mqttv3.MqttClient;
import org.eclipse.paho.client.mqttv3.MqttException;
import org.eclipse.paho.client.mqttv3.MqttMessage;
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import pt.marazul.identity.application.StaffAccountService;
import pt.marazul.identity.domain.StaffRole;
import pt.marazul.identity.api.IdentityController;
import pt.marazul.support.TestcontainersConfiguration;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
class AlertShockIT {
    private static final Duration SLO3 = Duration.ofSeconds(5);
    private static final String PASSWORD = "uma-palavra-passe-segura";

    private static MqttClient publisher;
    private static boolean adapterReady;

    @LocalServerPort
    int port;

    @Value("${marazul.telemetry.broker-url}")
    String brokerUrl;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    Clock clock;

    @Autowired
    StaffAccountService accounts;

    private String session;

    @BeforeEach
    void setUp() throws Exception {
        RestAssured.port = port;
        if (publisher == null) {
            publisher = new MqttClient(brokerUrl, "it-publisher-" + UUID.randomUUID(), new MemoryPersistence());
            publisher.connect();
        }
        jdbc.update("delete from telemetry_alert where vehicle_code = 'B-17'");
        jdbc.update("delete from telemetry_vehicle_state where vehicle_code = 'B-17'");
        session = operatorSession();
        waitForAdapterSubscription();
    }

    @AfterAll
    static void closePublisher() throws MqttException {
        if (publisher != null) {
            publisher.disconnect();
            publisher.close();
            publisher = null;
        }
    }

    @Test
    void shockReadingOfB17AtSaoBrasShowsUpInTheAlertListWithin5Seconds() throws Exception {
        publish("B-17", shock("B-17", clock.instant().truncatedTo(ChronoUnit.MILLIS)));

        await().atMost(SLO3).untilAsserted(() -> assertThat(b17Alerts())
                .singleElement().satisfies(a -> {
                    assertThat(a).containsEntry("hubId", "sao-bras");
                    assertThat(a).containsEntry("severity", "CRITICAL");
                }));
    }

    @Test
    void threeShockReadingsInTheSameMinuteLeaveASingleAlert() throws Exception {
        Instant base = clock.instant().truncatedTo(ChronoUnit.SECONDS).minusSeconds(10);
        publish("B-17", shock("B-17", base));
        publish("B-17", shock("B-17", base.plusSeconds(1)));
        publish("B-17", shock("B-17", base.plusSeconds(2)));

        await().atMost(SLO3).until(() -> !b17Alerts().isEmpty());
        // dá tempo às três leituras: o estado da bicicleta só avança para a última
        await().atMost(SLO3).untilAsserted(() -> assertThat(given().get("/api/telemetry/vehicles/B-17")
                .jsonPath().getString("lastReadingAt")).isEqualTo(base.plusSeconds(2).toString()));
        assertThat(b17Alerts()).hasSize(1);
    }

    private List<java.util.Map<String, Object>> b17Alerts() {
        Response all = given().cookie(IdentityController.AUTH_COOKIE, session).get("/api/alerts");
        assertThat(all.statusCode()).isEqualTo(200);
        return all.jsonPath().getList("findAll { it.vehicleCode == 'B-17' }");
    }

    private String operatorSession() {
        String email = "rui-" + System.nanoTime() + "@marazul.test";
        accounts.create(email, "Rui Sampaio", PASSWORD, StaffRole.COORDINATOR);
        Response csrf = given().get("/api/auth/csrf");
        return given().cookies(csrf.getCookies())
                .header(csrf.jsonPath().getString("headerName"), csrf.jsonPath().getString("token"))
                .contentType("application/json").body("{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}")
                .post("/api/auth/login").then().statusCode(200).extract().cookie(IdentityController.AUTH_COOKIE);
    }

    private void waitForAdapterSubscription() {
        if (adapterReady) {
            return;
        }
        await().atMost(Duration.ofSeconds(30)).pollInterval(Duration.ofMillis(300)).until(() -> {
            publishQuietly("B-WARMUP", shock("B-WARMUP", clock.instant().truncatedTo(ChronoUnit.MILLIS)).replace("\"shock\":true", "\"shock\":false"));
            return given().get("/api/telemetry/vehicles/B-WARMUP").statusCode() == 200;
        });
        adapterReady = true;
    }

    private static String shock(String vehicleId, Instant originAt) {
        return "{\"vehicleId\":\"" + vehicleId + "\",\"originAt\":\"" + originAt
                + "\",\"batteryPercentage\":80,\"locked\":true,\"hubId\":\"sao-bras\",\"shock\":true}";
    }

    private static synchronized void publish(String vehicleId, String json) throws MqttException {
        var message = new MqttMessage(json.getBytes(StandardCharsets.UTF_8));
        message.setQos(1);
        publisher.publish("marazul/vehicles/" + vehicleId + "/telemetry", message);
    }

    private static void publishQuietly(String vehicleId, String json) {
        try {
            publish(vehicleId, json);
        } catch (MqttException e) {
            throw new IllegalStateException(e);
        }
    }
}
