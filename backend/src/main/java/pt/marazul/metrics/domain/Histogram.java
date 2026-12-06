package pt.marazul.metrics.domain;

import java.util.Map;
import java.util.OptionalLong;

/** Cumulative counts per upper bound in seconds (Prometheus style) plus the total count. */
public record Histogram(Map<Double, Long> cumulativeByUpperBoundSeconds, long count) {
    public static Histogram empty() {
        throw new UnsupportedOperationException();
    }

    public static Histogram of(Map<Double, Long> cumulativeByUpperBoundSeconds, long count) {
        throw new UnsupportedOperationException();
    }

    public Histogram plus(Histogram other) {
        throw new UnsupportedOperationException();
    }

    public Histogram minus(Histogram other) {
        throw new UnsupportedOperationException();
    }

    public OptionalLong p95Millis() {
        throw new UnsupportedOperationException();
    }
}
