package pt.marazul.trip.infrastructure;

import org.springframework.jdbc.core.JdbcTemplate;
import pt.marazul.trip.api.TripStatistics;

import java.time.Instant;

public class JdbcTripStatistics implements TripStatistics {
    public JdbcTripStatistics(JdbcTemplate jdbc) {
    }

    @Override
    public long startedBetween(Instant fromInclusive, Instant toExclusive) {
        throw new UnsupportedOperationException();
    }
}
