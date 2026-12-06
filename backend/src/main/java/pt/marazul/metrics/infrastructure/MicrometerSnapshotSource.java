package pt.marazul.metrics.infrastructure;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.distribution.CountAtBucket;
import pt.marazul.metrics.application.CumulativeSnapshot;
import pt.marazul.metrics.application.CumulativeSnapshotSource;
import pt.marazul.metrics.domain.Histogram;

import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.TimeUnit;

public class MicrometerSnapshotSource implements CumulativeSnapshotSource {
    private final MeterRegistry registry;

    public MicrometerSnapshotSource(MeterRegistry registry) {
        this.registry = registry;
    }

    @Override
    public CumulativeSnapshot read() {
        long requests = 0;
        long serverErrors = 0;
        Histogram latency = Histogram.empty();
        for (Timer timer : registry.find("http.server.requests").timers()) {
            String uri = timer.getId().getTag("uri");
            if (uri == null || !uri.startsWith("/api/")) {
                continue;
            }
            requests += timer.count();
            if ("SERVER_ERROR".equals(timer.getId().getTag("outcome"))) {
                serverErrors += timer.count();
            }
            latency = latency.plus(histogramOf(timer));
        }
        Histogram delay = Histogram.empty();
        for (Timer timer : registry.find("marazul.telemetry.delay").timers()) {
            delay = delay.plus(histogramOf(timer));
        }
        return new CumulativeSnapshot(requests, serverErrors, latency, delay);
    }

    // count e baldes não se leem de forma atómica: sob carga um balde pode passar a contagem lida antes
    static long consistentCount(long count, Map<Double, Long> buckets) {
        return Math.max(count, buckets.values().stream().mapToLong(Long::longValue).max().orElse(0));
    }

    private static Histogram histogramOf(Timer timer) {
        Map<Double, Long> buckets = new TreeMap<>();
        for (CountAtBucket bucket : timer.takeSnapshot().histogramCounts()) {
            buckets.put(bucket.bucket(TimeUnit.SECONDS), (long) bucket.count());
        }
        return Histogram.of(buckets, consistentCount(timer.count(), buckets));
    }
}
