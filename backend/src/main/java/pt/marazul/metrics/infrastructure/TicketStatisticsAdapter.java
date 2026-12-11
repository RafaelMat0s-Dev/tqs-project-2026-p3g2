package pt.marazul.metrics.infrastructure;

import pt.marazul.maintenance.api.TicketStatistics;
import pt.marazul.metrics.application.TicketResolutionPort;

import java.time.Instant;

public class TicketStatisticsAdapter implements TicketResolutionPort {
    private final TicketStatistics statistics;

    public TicketStatisticsAdapter(TicketStatistics statistics) {
        this.statistics = statistics;
    }

    @Override
    public TicketResolution closedBetween(Instant fromInclusive, Instant toExclusive) {
        TicketStatistics.ClosedTickets closed = statistics.closedBetween(fromInclusive, toExclusive);
        return new TicketResolution(closed.closed(), closed.onTime());
    }
}
