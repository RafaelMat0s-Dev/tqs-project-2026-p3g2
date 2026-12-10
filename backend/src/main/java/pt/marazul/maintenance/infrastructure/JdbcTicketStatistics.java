package pt.marazul.maintenance.infrastructure;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import pt.marazul.maintenance.api.TicketStatistics;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

@Component
public class JdbcTicketStatistics implements TicketStatistics {
    private final JdbcTemplate jdbc;

    public JdbcTicketStatistics(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public ClosedTickets closedBetween(Instant fromInclusive, Instant toExclusive) {
        return jdbc.queryForObject("""
                SELECT count(*), count(*) FILTER (WHERE closed_at <= deadline)
                FROM maintenance_ticket
                WHERE state = 'CLOSED' AND closed_at >= ? AND closed_at < ?
                """, (rs, row) -> new ClosedTickets(rs.getInt(1), rs.getInt(2)),
                OffsetDateTime.ofInstant(fromInclusive, ZoneOffset.UTC),
                OffsetDateTime.ofInstant(toExclusive, ZoneOffset.UTC));
    }
}
