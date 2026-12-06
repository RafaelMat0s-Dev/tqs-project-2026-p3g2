package pt.marazul.metrics.infrastructure;

import org.junit.jupiter.api.Test;
import pt.marazul.metrics.application.CumulativeSnapshot;
import pt.marazul.metrics.application.CumulativeSnapshotSource;
import pt.marazul.metrics.application.TechnicalMetricsService;
import pt.marazul.metrics.domain.MetricsWindow;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class MetricsSamplerTest {
    @Test
    void sampleDelegatesToTheService() {
        AtomicInteger reads = new AtomicInteger();
        CumulativeSnapshotSource source = () -> {
            reads.incrementAndGet();
            return CumulativeSnapshot.empty();
        };
        var service = new TechnicalMetricsService(source, new MetricsWindow(),
                Clock.fixed(Instant.parse("2026-03-10T10:00:00Z"), ZoneOffset.UTC));

        new MetricsSampler(service).sample();

        assertThat(reads).hasValue(1);
    }
}
