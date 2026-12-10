package pt.marazul.trip.infrastructure;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import pt.marazul.trip.api.TripStatistics;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

@Component
public class JdbcTripStatistics implements TripStatistics {
    private final JdbcTemplate jdbc;

    public JdbcTripStatistics(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public long startedBetween(Instant fromInclusive, Instant toExclusive) {
        Long count = jdbc.queryForObject("SELECT count(*) FROM trip_trip WHERE started_at >= ? AND started_at < ?",
                Long.class, OffsetDateTime.ofInstant(fromInclusive, ZoneOffset.UTC),
                OffsetDateTime.ofInstant(toExclusive, ZoneOffset.UTC));
        return count == null ? 0 : count;
    }
}
