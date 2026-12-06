package pt.marazul.trip.application;

import java.time.Duration;

@FunctionalInterface
public interface ReturnWarningMetrics {
    void warningIssued(Duration latency);
}
