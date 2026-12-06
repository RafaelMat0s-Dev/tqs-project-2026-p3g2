package pt.marazul.metrics.application;

import pt.marazul.metrics.domain.MetricsWindow;
import pt.marazul.metrics.domain.MinuteSample;
import pt.marazul.metrics.domain.TechnicalSummary;

import java.time.Clock;

public class TechnicalMetricsService {
    private final CumulativeSnapshotSource source;
    private final MetricsWindow window;
    private final Clock clock;
    private CumulativeSnapshot previous = CumulativeSnapshot.empty();

    public TechnicalMetricsService(CumulativeSnapshotSource source, MetricsWindow window, Clock clock) {
        this.source = source;
        this.window = window;
        this.clock = clock;
    }

    public synchronized void sample() {
        CumulativeSnapshot current = source.read();
        boolean restarted = current.requests() < previous.requests()
                || current.serverErrors() < previous.serverErrors()
                || current.latency().count() < previous.latency().count()
                || current.telemetryDelay().count() < previous.telemetryDelay().count();
        CumulativeSnapshot base = restarted ? CumulativeSnapshot.empty() : previous;
        previous = current;
        long requests = current.requests() - base.requests();
        var latency = current.latency().minus(base.latency());
        var delay = current.telemetryDelay().minus(base.telemetryDelay());
        if (requests == 0 && latency.count() == 0 && delay.count() == 0) {
            return;
        }
        window.add(new MinuteSample(clock.instant(), requests, current.serverErrors() - base.serverErrors(),
                latency, delay));
    }

    public TechnicalSummary current() {
        return window.summary(clock.instant());
    }
}
