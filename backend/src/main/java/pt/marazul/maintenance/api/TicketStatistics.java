package pt.marazul.maintenance.api;

import java.time.Instant;

public interface TicketStatistics {
    ClosedTickets closedBetween(Instant fromInclusive, Instant toExclusive);

    record ClosedTickets(int closed, int onTime) {
    }
}
