package pt.marazul.metrics.domain;

import java.time.Instant;

public class MetricsWindow {
    public void add(MinuteSample sample) {
        throw new UnsupportedOperationException();
    }

    public TechnicalSummary summary(Instant now) {
        throw new UnsupportedOperationException();
    }
}
