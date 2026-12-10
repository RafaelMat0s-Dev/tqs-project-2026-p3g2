package pt.marazul.trip.infrastructure;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class MicrometerReturnWarningMetricsTest {
    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    private final MicrometerReturnWarningMetrics metrics = new MicrometerReturnWarningMetrics(registry);

    @Test
    void theSeriesExistFromTheStartWithoutTags() {
        Counter counter = registry.get("marazul.trips.return.warnings").counter();
        Timer timer = registry.get("marazul.trips.return.warning.latency").timer();

        assertThat(counter.count()).isZero();
        assertThat(counter.getId().getTags()).isEmpty();
        assertThat(timer.getId().getTags()).isEmpty();
    }

    @Test
    void anIssuedWarningCountsOnceAndRecordsItsLatency() {
        metrics.warningIssued(Duration.ofMillis(1500));

        assertThat(registry.get("marazul.trips.return.warnings").counter().count()).isEqualTo(1);
        Timer timer = registry.get("marazul.trips.return.warning.latency").timer();
        assertThat(timer.count()).isEqualTo(1);
        assertThat(timer.totalTime(java.util.concurrent.TimeUnit.MILLISECONDS)).isEqualTo(1500);
    }
}
