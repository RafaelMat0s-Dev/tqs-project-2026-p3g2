package pt.marazul.metrics.infrastructure;

import pt.marazul.metrics.application.TripUsagePort;
import pt.marazul.trip.api.TripStatistics;

import java.time.Instant;

public class TripStatisticsAdapter implements TripUsagePort {
    public TripStatisticsAdapter(TripStatistics statistics) {
    }

    @Override
    public long startedBetween(Instant fromInclusive, Instant toExclusive) {
        throw new UnsupportedOperationException();
    }
}
