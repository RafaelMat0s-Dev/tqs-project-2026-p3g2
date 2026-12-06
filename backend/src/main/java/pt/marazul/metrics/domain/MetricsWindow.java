package pt.marazul.metrics.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.OptionalLong;
import java.util.TreeMap;

public class MetricsWindow {
    private static final Duration SPAN = Duration.ofHours(24);

    private final TreeMap<Instant, MinuteSample> samples = new TreeMap<>();

    public synchronized void add(MinuteSample sample) {
        samples.merge(sample.minute(), sample, MetricsWindow::merge);
        samples.headMap(samples.lastKey().minus(SPAN)).clear();
    }

    public synchronized TechnicalSummary summary(Instant now) {
        long requests = 0;
        long errors = 0;
        Histogram latency = Histogram.empty();
        Histogram delay = Histogram.empty();
        for (MinuteSample s : samples.subMap(now.minus(SPAN), false, now, true).values()) {
            requests += s.requests();
            errors += s.serverErrors();
            latency = latency.plus(s.latency());
            delay = delay.plus(s.telemetryDelay());
        }
        OptionalLong tenths = requests == 0 ? OptionalLong.empty()
                : OptionalLong.of(Math.floorDiv(errors * 2000 + requests, requests * 2));
        var delayP95 = delay.p95Millis();
        return new TechnicalSummary(requests, latency.p95Millis(), tenths, delayP95,
                tenths.isPresent() && tenths.getAsLong() > 10 * SloLimits.SERVER_ERROR_PERCENT,
                delayP95.isPresent() && delayP95.getAsLong() > SloLimits.TELEMETRY_DELAY_MILLIS);
    }

    private static MinuteSample merge(MinuteSample a, MinuteSample b) {
        return new MinuteSample(a.minute(), a.requests() + b.requests(), a.serverErrors() + b.serverErrors(),
                a.latency().plus(b.latency()), a.telemetryDelay().plus(b.telemetryDelay()));
    }
}
