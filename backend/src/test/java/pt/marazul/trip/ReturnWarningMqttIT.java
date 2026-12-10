package pt.marazul.trip;

import io.restassured.RestAssured;
import io.restassured.response.Response;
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
import pt.marazul.fleet.api.VehicleView;
import pt.marazul.support.TestcontainersConfiguration;
import pt.marazul.support.TripJourneys;
import pt.marazul.support.TripJourneys.GuestAccess;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.equalTo;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "marazul.trip.expiry-interval=1h")
@Import({TestcontainersConfiguration.class, TripJourneys.Configuration.class,
        TripJourneys.BeforeTheReturnDeadline.class})
class ReturnWarningMqttIT {
    private static final Duration SLO = Duration.ofSeconds(5);

    private static MqttClient publisher;
    private static boolean adapterReady;

    @LocalServerPort
    int port;

    @Value("${marazul.telemetry.broker-url}")
    String brokerUrl;

    @Autowired
    Clock clock;

    @Autowired
    TripJourneys journeys;

    @BeforeEach
    void connect() throws MqttException {
        RestAssured.port = port;
        if (publisher == null) {
            publisher = new MqttClient(brokerUrl, "it-warning-publisher-" + UUID.randomUUID(), new MemoryPersistence());
            publisher.connect();
        }
        waitForAdapterSubscription();
    }

    @AfterAll
    static void disconnect() throws MqttException {
        if (publisher != null) {
            publisher.disconnect();
            publisher.close();
            publisher = null;
        }
    }

    @Test
    void aReadingOf24PercentPublishedOnTheBrokerShowsTheWarningAndALaterOneDoesNotRepeatIt() throws Exception {
        var network = journeys.registerNetwork();
        GuestAccess marta = journeys.guest("Marta");
        VehicleView bike = journeys.bikeAt(network.hub());
        String tripId = journeys.unlock(marta.token(), journeys.reservationOf(marta, bike), network.viewpoint())
                .jsonPath().getString("id");
        Instant first = clock.instant().truncatedTo(ChronoUnit.MILLIS);

        publish(bike.code(), first, 24);

        await().atMost(SLO).until(() -> journeys.trip(marta.token(), tripId).jsonPath().getMap("returnWarning") != null);
        Response warned = journeys.trip(marta.token(), tripId);
        String issuedAt = warned.jsonPath().getString("returnWarning.issuedAt");
        assertThat(warned.jsonPath().getInt("returnWarning.batteryPercentage")).isEqualTo(24);

        publish(bike.code(), first.plusSeconds(1), 18);

        await().atMost(SLO).untilAsserted(() -> given().get("/api/telemetry/vehicles/{code}", bike.code())
                .then().statusCode(200).body("batteryPercentage", equalTo(18)));
        await().during(Duration.ofSeconds(1)).atMost(SLO).untilAsserted(() -> {
            Response trip = journeys.trip(marta.token(), tripId);
            assertThat(trip.jsonPath().getString("returnWarning.issuedAt")).isEqualTo(issuedAt);
            assertThat(trip.jsonPath().getInt("returnWarning.batteryPercentage")).isEqualTo(24);
        });
    }

    @Test
    void aReadingOf25PercentPublishedOnTheBrokerDoesNotWarn() throws Exception {
        var network = journeys.registerNetwork();
        GuestAccess marta = journeys.guest("Marta");
        VehicleView bike = journeys.bikeAt(network.hub());
        String tripId = journeys.unlock(marta.token(), journeys.reservationOf(marta, bike), network.viewpoint())
                .jsonPath().getString("id");

        publish(bike.code(), clock.instant().truncatedTo(ChronoUnit.MILLIS), 25);

        await().atMost(SLO).untilAsserted(() -> given().get("/api/telemetry/vehicles/{code}", bike.code())
                .then().statusCode(200).body("batteryPercentage", equalTo(25)));
        await().during(Duration.ofSeconds(1)).atMost(SLO).untilAsserted(() ->
                assertThat(journeys.trip(marta.token(), tripId).jsonPath().getMap("returnWarning")).isNull());
    }

    private void waitForAdapterSubscription() {
        if (adapterReady) {
            return;
        }
        await().atMost(Duration.ofSeconds(30)).pollInterval(Duration.ofMillis(300)).until(() -> {
            publishQuietly("B-WARMUP", clock.instant().truncatedTo(ChronoUnit.MILLIS), 90);
            return given().get("/api/telemetry/vehicles/B-WARMUP").statusCode() == 200;
        });
        adapterReady = true;
    }

    private static void publish(String vehicleCode, Instant originAt, int battery) throws MqttException {
        String json = "{\"vehicleId\":\"" + vehicleCode + "\",\"originAt\":\"" + originAt + "\",\"batteryPercentage\":"
                + battery + ",\"locked\":false,\"hubId\":null,\"shock\":false}";
        MqttMessage message = new MqttMessage(json.getBytes(StandardCharsets.UTF_8));
        message.setQos(1);
        synchronized (ReturnWarningMqttIT.class) {
            publisher.publish("marazul/vehicles/" + vehicleCode + "/telemetry", message);
        }
    }

    private static void publishQuietly(String vehicleCode, Instant originAt, int battery) {
        try {
            publish(vehicleCode, originAt, battery);
        } catch (MqttException e) {
            throw new IllegalStateException(e);
        }
    }
}
