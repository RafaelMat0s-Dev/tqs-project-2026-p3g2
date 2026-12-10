package pt.marazul.trip.api;

import java.time.Instant;

public interface TripStatistics {
    long startedBetween(Instant fromInclusive, Instant toExclusive);
}
