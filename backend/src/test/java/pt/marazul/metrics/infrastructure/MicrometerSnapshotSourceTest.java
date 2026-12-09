package pt.marazul.metrics.infrastructure;

import io.micrometer.core.instrument.Meter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.distribution.DistributionStatisticConfig;
import io.micrometer.core.instrument.distribution.HistogramSnapshot;
import io.micrometer.core.instrument.distribution.pause.PauseDetector;
import io.micrometer.prometheusmetrics.PrometheusConfig;
import io.micrometer.prometheusmetrics.PrometheusMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import pt.marazul.metrics.application.CumulativeSnapshot;

import java.time.Duration;
import java.util.concurrent.Callable;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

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

    @Test
    void requestsFinishingBetweenTheReadsDoNotBreakTheNextSample() {
        // pedidos que terminam depois de os baldes serem lidos e antes de outra leitura do count()
        RacingTimer[] racing = new RacingTimer[1];
        MeterRegistry racingRegistry = new PrometheusMeterRegistry(PrometheusConfig.DEFAULT) {
            @Override
            protected Timer newTimer(Meter.Id id, DistributionStatisticConfig config, PauseDetector detector) {
                racing[0] = new RacingTimer(super.newTimer(id, config, detector));
                return racing[0];
            }
        };
        Timer timer = Timer.builder("http.server.requests").tag("uri", "/api/hubs").tag("outcome", "SUCCESS")
                .publishPercentileHistogram().register(racingRegistry);
        MicrometerSnapshotSource racingSource = new MicrometerSnapshotSource(racingRegistry);
        record(timer, 10, 10);
        racing[0].afterNextSnapshot(() -> record(timer, 5, 10));

        CumulativeSnapshot first = racingSource.read();
        record(timer, 3, 10);
        CumulativeSnapshot second = racingSource.read();

        assertThatCode(() -> second.latency().minus(first.latency())).doesNotThrowAnyException();
        assertThat(first.latency().count()).isEqualTo(first.requests());
        assertThat(second.latency().minus(first.latency()).count()).isEqualTo(second.requests() - first.requests());
    }

    /** Timer que deixa terminar pedidos logo depois de entregar os baldes, como acontece sob carga. */
    private static final class RacingTimer implements Timer {
        private final Timer delegate;
        private Runnable afterSnapshot = () -> { };

        RacingTimer(Timer delegate) {
            this.delegate = delegate;
        }

        void afterNextSnapshot(Runnable action) {
            afterSnapshot = action;
        }

        @Override
        public HistogramSnapshot takeSnapshot() {
            HistogramSnapshot snapshot = delegate.takeSnapshot();
            Runnable action = afterSnapshot;
            afterSnapshot = () -> { };
            action.run();
            return snapshot;
        }

        @Override
        public Id getId() {
            return delegate.getId();
        }

        @Override
        public Iterable<io.micrometer.core.instrument.Measurement> measure() {
            return delegate.measure();
        }

        @Override
        public void record(long amount, TimeUnit unit) {
            delegate.record(amount, unit);
        }

        @Override
        public <T> T record(Supplier<T> supplier) {
            return delegate.record(supplier);
        }

        @Override
        public <T> T recordCallable(Callable<T> callable) throws Exception {
            return delegate.recordCallable(callable);
        }

        @Override
        public void record(Runnable runnable) {
            delegate.record(runnable);
        }

        @Override
        public long count() {
            return delegate.count();
        }

        @Override
        public double totalTime(TimeUnit unit) {
            return delegate.totalTime(unit);
        }

        @Override
        public double max(TimeUnit unit) {
            return delegate.max(unit);
        }

        @Override
        public TimeUnit baseTimeUnit() {
            return delegate.baseTimeUnit();
        }
    }
}
