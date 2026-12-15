package pt.marazul.telemetry.infrastructure;

import org.eclipse.paho.client.mqttv3.IMqttActionListener;
import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken;
import org.eclipse.paho.client.mqttv3.IMqttToken;
import org.eclipse.paho.client.mqttv3.MqttAsyncClient;
import org.eclipse.paho.client.mqttv3.MqttCallbackExtended;
import org.eclipse.paho.client.mqttv3.MqttConnectOptions;
import org.eclipse.paho.client.mqttv3.MqttException;
import org.eclipse.paho.client.mqttv3.MqttMessage;
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;
import pt.marazul.telemetry.application.TelemetryListener;
import pt.marazul.telemetry.application.TelemetrySource;
import pt.marazul.telemetry.domain.InvalidTelemetryReading;

import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;

@Component
class MqttTelemetryAdapter implements TelemetrySource, SmartLifecycle {
    private static final Logger log = LoggerFactory.getLogger(MqttTelemetryAdapter.class);
    private static final int QOS = 1;
    private static final Duration RETRY_INTERVAL = Duration.ofSeconds(2);

    private final String brokerUrl;
    private final String topicFilter;
    private final String clientIdPrefix;
    private final String username;
    private final String password;
    private final TelemetryMessageParser parser;

    private volatile TelemetryListener listener;
    private volatile Session session;

    MqttTelemetryAdapter(@Value("${marazul.telemetry.broker-url}") String brokerUrl,
                         @Value("${marazul.telemetry.topic-filter:marazul/vehicles/+/telemetry}") String topicFilter,
                         @Value("${marazul.telemetry.client-id:marazul-backend-}") String clientIdPrefix,
                         @Value("${marazul.telemetry.username:}") String username,
                         @Value("${marazul.telemetry.password:}") String password,
                         TelemetryMessageParser parser) {
        this.brokerUrl = brokerUrl;
        this.topicFilter = topicFilter;
        this.clientIdPrefix = clientIdPrefix;
        this.username = username;
        this.password = password;
        this.parser = parser;
    }

    @Override
    public void subscribe(TelemetryListener listener) {
        this.listener = listener;
    }

    @Override
    public void start() {
        try {
            var next = new Session(new MqttAsyncClient(brokerUrl, clientIdPrefix + UUID.randomUUID(),
                    new MemoryPersistence()));
            session = next;
            next.open();
        } catch (MqttException e) {
            log.error("Cliente MQTT inválido para {}", brokerUrl, e);
        }
    }

    @Override
    public void stop() {
        var current = session;
        session = null;
        if (current != null) {
            current.close();
        }
    }

    @Override
    public boolean isRunning() {
        return session != null;
    }

    private void receive(String topic, MqttMessage message) {
        var target = listener;
        try {
            target.onReading(parser.parse(topic, message.getPayload()));
        } catch (Exception e) {
            if (e instanceof InvalidTelemetryReading) {
                log.warn("Mensagem de telemetria rejeitada em {}: {}", topic, e.getMessage());
            } else {
                log.error("Erro ao processar telemetria em {}", topic, e);
            }
            try {
                target.onInvalidMessage(String.valueOf(e.getMessage()));
            } catch (Exception inner) {
                log.error("Falha ao registar mensagem rejeitada", inner);
            }
        }
    }

    private final class Session implements MqttCallbackExtended {
        private final MqttAsyncClient client;
        private final ScheduledExecutorService retries = Executors.newSingleThreadScheduledExecutor(runnable -> {
            var thread = new Thread(runnable, "mqtt-telemetry-connect");
            thread.setDaemon(true);
            return thread;
        });
        private final MqttConnectRetry retry = new MqttConnectRetry(this::connect, retries, RETRY_INTERVAL);
        private volatile boolean closed;

        private Session(MqttAsyncClient client) {
            this.client = client;
        }

        void open() {
            client.setCallback(this);
            retry.start();
        }

        void close() {
            closed = true;
            retry.stop();
            retries.shutdownNow();
            discard();
        }

        private void discard() {
            try {
                client.disconnectForcibly(0, 1);
                client.close(true);
            } catch (MqttException e) {
                log.debug("Cliente MQTT ainda ocupado; é fechado quando a ligação terminar", e);
            }
        }

        private Object connect() throws MqttException {
            var options = new MqttConnectOptions();
            options.setAutomaticReconnect(true);
            options.setCleanSession(true);
            options.setConnectionTimeout(5);
            options.setMqttVersion(MqttConnectOptions.MQTT_VERSION_3_1_1);
            if (!username.isBlank()) {
                options.setUserName(username);
                options.setPassword(password.toCharArray());
            }
            return client.connect(options, null, new IMqttActionListener() {
                @Override
                public void onSuccess(IMqttToken token) {
                    retry.onConnected();
                    log.info("Ligado ao broker MQTT {}", brokerUrl);
                }

                @Override
                public void onFailure(IMqttToken token, Throwable exception) {
                    if (closed) {
                        discard();
                        return;
                    }
                    log.warn("Broker MQTT {} indisponível; nova tentativa em {} s", brokerUrl,
                            RETRY_INTERVAL.toSeconds());
                    retry.onConnectFailed();
                }
            });
        }

        @Override
        public void connectComplete(boolean reconnect, String serverUri) {
            if (closed) {
                discard();
                return;
            }
            try {
                client.subscribe(topicFilter, QOS, null, new IMqttActionListener() {
                    @Override
                    public void onSuccess(IMqttToken token) {
                        log.info("Subscrito {} (reconexão: {})", topicFilter, reconnect);
                    }

                    @Override
                    public void onFailure(IMqttToken token, Throwable exception) {
                        log.error("Falha ao subscrever {}", topicFilter, exception);
                    }
                });
            } catch (MqttException e) {
                log.error("Falha ao subscrever {}", topicFilter, e);
            }
        }

        @Override
        public void connectionLost(Throwable cause) {
            log.warn("Ligação MQTT perdida; reconexão automática", cause);
        }

        @Override
        public void messageArrived(String topic, MqttMessage message) {
            if (!closed) {
                receive(topic, message);
            }
        }

        @Override
        public void deliveryComplete(IMqttDeliveryToken token) {
        }
    }
}
