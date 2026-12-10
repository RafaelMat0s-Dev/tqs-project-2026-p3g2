package pt.marazul.metrics.application;

import pt.marazul.metrics.domain.Histogram;

/** Contagens acumuladas desde o arranque do processo. */
public record CumulativeSnapshot(long requests, long serverErrors, Histogram latency, Histogram telemetryDelay) {
    public static CumulativeSnapshot empty() {
        return new CumulativeSnapshot(0, 0, Histogram.empty(), Histogram.empty());
    }
}
