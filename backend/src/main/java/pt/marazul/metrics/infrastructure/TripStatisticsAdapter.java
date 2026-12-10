package pt.marazul.metrics.infrastructure;

import pt.marazul.metrics.application.TripUsagePort;
import pt.marazul.trip.api.TripStatistics;

import java.time.Instant;

public class TripStatisticsAdapter implements TripUsagePort {
    private final TripStatistics statistics;

    public TripStatisticsAdapter(TripStatistics statistics) {
        this.statistics = statistics;
    }

    @Override
    public long startedBetween(Instant fromInclusive, Instant toExclusive) {
        return statistics.startedBetween(fromInclusive, toExclusive);
    }
}
