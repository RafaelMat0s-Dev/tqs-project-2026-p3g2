package pt.marazul.maintenance.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import pt.marazul.maintenance.api.TicketStatistics;
import pt.marazul.maintenance.api.TicketStatistics.ClosedTickets;
import pt.marazul.support.TestcontainersConfiguration;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class JdbcTicketStatisticsIT {
    // período isolado das datas de outros testes
    private static final Instant FROM = Instant.parse("2031-03-01T00:00:00Z");
    private static final Instant TO = Instant.parse("2031-04-01T00:00:00Z");

    @Autowired TicketStatistics statistics;
    @Autowired JdbcTemplate jdbc;

    @AfterEach
    void cleanUp() {
        jdbc.update("DELETE FROM maintenance_ticket WHERE vehicle_code LIKE 'STAT-%'");
    }

    private static OffsetDateTime utc(Instant instant) {
        return OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    private void insertClosed(String code, Instant deadline, Instant closedAt) {
        jdbc.update("""
                INSERT INTO maintenance_ticket (id, vehicle_id, vehicle_code, severity, description, state,
                    opened_at, deadline, closed_at, resolution)
                VALUES (?, ?, ?, 'CRITICAL', 'Travão avariado', 'CLOSED', ?, ?, ?, 'Travão substituído')
                """, UUID.randomUUID(), UUID.randomUUID(), code, utc(FROM.minusSeconds(86400)), utc(deadline),
                utc(closedAt));
    }

    @Test
    void countsClosedAndOnTimeInThePeriod() {
        Instant deadline = FROM.plusSeconds(7200);
        insertClosed("STAT-1", deadline, deadline.minusSeconds(600));
        insertClosed("STAT-2", deadline, deadline.minusSeconds(60));
        insertClosed("STAT-3", deadline, deadline.plusSeconds(60));

        assertThat(statistics.closedBetween(FROM, TO)).isEqualTo(new ClosedTickets(3, 2));
    }

    @Test
    void closedExactlyAtTheDeadlineIsOnTime() {
        Instant deadline = FROM.plusSeconds(7200);
        insertClosed("STAT-1", deadline, deadline);

        assertThat(statistics.closedBetween(FROM, TO)).isEqualTo(new ClosedTickets(1, 1));
    }

    @Test
    void periodIncludesItsStartAndExcludesItsEnd() {
        insertClosed("STAT-1", TO.plusSeconds(3600), FROM);
        insertClosed("STAT-2", TO.plusSeconds(3600), TO);
        insertClosed("STAT-3", TO.plusSeconds(3600), FROM.minusSeconds(1));

        assertThat(statistics.closedBetween(FROM, TO)).isEqualTo(new ClosedTickets(1, 1));
    }

    @Test
    void openTicketsAreNotCounted() {
        jdbc.update("""
                INSERT INTO maintenance_ticket (id, vehicle_id, vehicle_code, severity, description, state,
                    opened_at, deadline)
                VALUES (?, ?, 'STAT-OPEN', 'CRITICAL', 'Travão avariado', 'OPEN', ?, ?)
                """, UUID.randomUUID(), UUID.randomUUID(), utc(FROM), utc(FROM.plusSeconds(3600)));

        assertThat(statistics.closedBetween(FROM, TO)).isEqualTo(new ClosedTickets(0, 0));
    }
}
