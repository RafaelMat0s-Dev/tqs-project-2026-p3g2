package pt.marazul.metrics.domain;

import java.time.Instant;

public record MinuteSample(Instant minute, long requests, long serverErrors, Histogram latency, Histogram telemetryDelay) {
    public MinuteSample {
        throw new UnsupportedOperationException();
    }
}
