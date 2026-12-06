package pt.marazul.metrics.application;

import pt.marazul.metrics.domain.MetricsWindow;
import pt.marazul.metrics.domain.TechnicalSummary;

import java.time.Clock;

public class TechnicalMetricsService {
    public TechnicalMetricsService(CumulativeSnapshotSource source, MetricsWindow window, Clock clock) {
    }

    public void sample() {
        throw new UnsupportedOperationException();
    }

    public TechnicalSummary current() {
        throw new UnsupportedOperationException();
    }
}
