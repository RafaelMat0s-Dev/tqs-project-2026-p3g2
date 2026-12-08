package pt.marazul.metrics.infrastructure;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.prometheusmetrics.PrometheusConfig;
import io.micrometer.prometheusmetrics.PrometheusMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import pt.marazul.metrics.application.CumulativeSnapshot;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class MicrometerSnapshotSourceTest {
    private MeterRegistry registry;
    private MicrometerSnapshotSource source;

    @BeforeEach
    void setUp() {
        // o registo de produção é o do Prometheus; o Simple não gera os baldes dos percentis
        registry = new PrometheusMeterRegistry(PrometheusConfig.DEFAULT);
        source = new MicrometerSnapshotSource(registry);
    }

    private Timer http(String uri, String outcome) {
        return Timer.builder("http.server.requests").tag("uri", uri).tag("outcome", outcome)
                .publishPercentileHistogram().register(registry);
    }

    private static void record(Timer timer, int times, long millis) {
        for (int i = 0; i < times; i++) {
            timer.record(Duration.ofMillis(millis));
        }
    }

    @Test
    void emptyRegistryGivesEmptySnapshot() {
        assertThat(source.read()).isEqualTo(CumulativeSnapshot.empty());
    }

    @Test
    void onlyApiUrisAreCounted() {
        record(http("/api/hubs/{hubId}/vehicles", "SUCCESS"), 3, 10);
        record(http("/actuator/prometheus", "SUCCESS"), 50, 10);

        assertThat(source.read().requests()).isEqualTo(3);
    }

    @Test
    void serverErrorsAreCountedByOutcome() {
        record(http("/api/hubs/{hubId}/vehicles", "SUCCESS"), 9, 10);
        record(http("/api/hubs/{hubId}/vehicles", "SERVER_ERROR"), 1, 10);
        record(http("/api/hubs/{hubId}/vehicles", "CLIENT_ERROR"), 2, 10);

        CumulativeSnapshot s = source.read();

        assertThat(s.requests()).isEqualTo(12);
        assertThat(s.serverErrors()).isEqualTo(1);
    }

    @Test
    void differentUrisAreSummed() {
        record(http("/api/hubs/{hubId}/vehicles", "SUCCESS"), 4, 10);
        record(http("/api/auth/login", "SUCCESS"), 6, 10);

        CumulativeSnapshot s = source.read();

        assertThat(s.requests()).isEqualTo(10);
        assertThat(s.latency().count()).isEqualTo(10);
    }

    @Test
    void latencyP95ComesFromTheRecordedDurations() {
        record(http("/api/hubs/{hubId}/vehicles", "SUCCESS"), 100, 250);

        // primeiro limite do histograma >= 250 ms; o valor exato confirma-se ao correr
        assertThat(source.read().latency().p95Millis().getAsLong()).isBetween(250L, 400L);
    }

    @Test
    void latencyHistogramsOfDifferentUrisMergeIntoOneP95() {
        record(http("/api/hubs/{hubId}/vehicles", "SUCCESS"), 90, 10);
        record(http("/api/auth/login", "SUCCESS"), 10, 3000);

        // 10 % dos pedidos lentos: o p95 cai no grupo lento
        assertThat(source.read().latency().p95Millis().getAsLong()).isGreaterThanOrEqualTo(3000L);
    }

    @Test
    void telemetryDelayIsReadFromItsOwnTimer() {
        Timer delay = Timer.builder("marazul.telemetry.delay").publishPercentileHistogram()
                .serviceLevelObjectives(Duration.ofSeconds(5)).register(registry);
        record(delay, 20, 2000);

        CumulativeSnapshot s = source.read();

        assertThat(s.telemetryDelay().count()).isEqualTo(20);
        assertThat(s.telemetryDelay().p95Millis().getAsLong()).isBetween(2000L, 2500L);
        assertThat(s.requests()).isZero();
    }

    @Test
    void onlyUrisUnderApiSlashCount() {
        Timer.builder("http.server.requests").tag("uri", "/apiary/x").tag("outcome", "SUCCESS")
                .publishPercentileHistogram().register(registry).record(Duration.ofMillis(10));
        Timer.builder("http.server.requests").tag("uri", "/api/hubs").tag("outcome", "SUCCESS")
                .publishPercentileHistogram().register(registry).record(Duration.ofMillis(10));

        assertThat(source.read().requests()).isEqualTo(1);
    }

    @Test
    void bucketsNeverExceedTheCountReadAtTheSameTime() {
        // a contagem e os baldes do Micrometer não se leem de forma atómica: sob carga um balde pode passar a contagem
        assertThat(MicrometerSnapshotSource.consistentCount(5, java.util.Map.of(0.1, 3L, 0.5, 6L))).isEqualTo(6);
        assertThat(MicrometerSnapshotSource.consistentCount(7, java.util.Map.of(0.1, 3L, 0.5, 6L))).isEqualTo(7);
        assertThat(MicrometerSnapshotSource.consistentCount(0, java.util.Map.of())).isZero();
    }
}
