package pt.marazul.telemetry.infrastructure;

import org.eclipse.paho.client.mqttv3.MqttClient;
import org.eclipse.paho.client.mqttv3.MqttException;
import org.eclipse.paho.client.mqttv3.MqttMessage;
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.GenericContainer;
import pt.marazul.support.GatedTcpProxy;
import pt.marazul.support.MosquittoContainers;
import pt.marazul.telemetry.application.TelemetryListener;
import pt.marazul.telemetry.domain.TelemetryReading;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

class MqttTelemetryAdapterRestartIT {
    private static final GenericContainer<?> BROKER = MosquittoContainers.create();
    private static final Duration TIMEOUT = Duration.ofSeconds(10);
    private static final Duration STABILITY = Duration.ofSeconds(4);

    private final List<TelemetryReading> readings = new CopyOnWriteArrayList<>();
    private GatedTcpProxy proxy;
    private MqttTelemetryAdapter adapter;

    @BeforeAll
    static void startBroker() {
        BROKER.start();
    }

    @AfterAll
    static void stopBroker() {
        BROKER.stop();
    }

    @BeforeEach
    void createAdapter() throws IOException {
        proxy = new GatedTcpProxy(BROKER.getHost(), BROKER.getMappedPort(MosquittoContainers.MQTT_PORT));
        adapter = new MqttTelemetryAdapter(proxy.url(), "marazul/vehicles/+/telemetry", "it-restart-", "", "",
                new TelemetryMessageParser(JsonMapper.builder().build()));
        adapter.subscribe(new TelemetryListener() {
            @Override
            public void onReading(TelemetryReading reading) {
                readings.add(reading);
            }

            @Override
            public void onInvalidMessage(String reason) {
                throw new AssertionError(reason);
            }
        });
    }

    @AfterEach
    void stopAdapter() throws IOException {
        adapter.stop();
        proxy.close();
    }

    @Test
    void restartingWhileTheConnectionIsStillOpeningLeavesASingleConnectedClient() throws MqttException {
        proxy.hold();
        adapter.start();
        await().atMost(TIMEOUT).until(() -> proxy.accepted() == 1);

        adapter.stop();
        adapter.start();
        await().atMost(TIMEOUT).until(() -> proxy.accepted() >= 2);
        proxy.release();

        await().atMost(TIMEOUT).until(() -> proxy.open() == 1);
        int settled = proxy.accepted();
        await().during(STABILITY).atMost(TIMEOUT).until(() -> proxy.accepted() == settled && proxy.open() == 1);
        publish("B-07");
        await().atMost(TIMEOUT).until(() -> !readings.isEmpty());
        await().during(Duration.ofSeconds(1)).atMost(TIMEOUT).until(() -> readings.size() == 1);
        assertThat(readings.getFirst().vehicleCode()).isEqualTo("B-07");
    }

    @Test
    void aRestartedAdapterKeepsRetryingUntilTheBrokerAnswers() {
        adapter.start();
        await().atMost(TIMEOUT).until(() -> proxy.open() == 1);
        adapter.stop();
        await().atMost(TIMEOUT).until(() -> proxy.open() == 0);

        proxy.refuse(true);
        int before = proxy.accepted();
        adapter.start();
        await().atMost(TIMEOUT).until(() -> proxy.accepted() > before);
        proxy.refuse(false);

        await().atMost(TIMEOUT).until(() -> proxy.open() == 1);
    }

    private static void publish(String vehicleCode) throws MqttException {
        var publisher = new MqttClient(MosquittoContainers.brokerUrl(BROKER), "it-restart-publisher-" + UUID.randomUUID(),
                new MemoryPersistence());
        publisher.connect();
        String json = "{\"vehicleId\":\"" + vehicleCode + "\",\"originAt\":\"2026-12-07T10:00:00Z\","
                + "\"batteryPercentage\":80,\"locked\":true,\"hubId\":null,\"shock\":false}";
        var message = new MqttMessage(json.getBytes(StandardCharsets.UTF_8));
        message.setQos(1);
        publisher.publish("marazul/vehicles/" + vehicleCode + "/telemetry", message);
        publisher.disconnect();
        publisher.close();
    }
}
