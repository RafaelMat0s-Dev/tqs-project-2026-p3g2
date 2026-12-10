package pt.marazul.metrics.application;

import java.time.Instant;

public interface TripUsagePort {
    long startedBetween(Instant fromInclusive, Instant toExclusive);
}
