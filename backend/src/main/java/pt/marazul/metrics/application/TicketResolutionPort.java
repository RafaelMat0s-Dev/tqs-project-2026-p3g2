package pt.marazul.metrics.application;

import java.time.Instant;

public interface TicketResolutionPort {
    TicketResolution closedBetween(Instant fromInclusive, Instant toExclusive);

    record TicketResolution(int closed, int onTime) {
    }
}
