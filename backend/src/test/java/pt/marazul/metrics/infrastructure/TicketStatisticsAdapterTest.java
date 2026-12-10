package pt.marazul.metrics.infrastructure;

import org.junit.jupiter.api.Test;
import pt.marazul.maintenance.api.TicketStatistics.ClosedTickets;
import pt.marazul.metrics.application.TicketResolutionPort.TicketResolution;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class TicketStatisticsAdapterTest {
    @Test
    void passesThePeriodAndCopiesTheCounts() {
        Instant from = Instant.parse("2026-01-01T00:00:00Z");
        Instant to = Instant.parse("2026-02-01T00:00:00Z");
        TicketStatisticsAdapter adapter = new TicketStatisticsAdapter(
                (f, t) -> f.equals(from) && t.equals(to) ? new ClosedTickets(3, 2) : new ClosedTickets(-1, -1));

        assertThat(adapter.closedBetween(from, to)).isEqualTo(new TicketResolution(3, 2));
    }
}
