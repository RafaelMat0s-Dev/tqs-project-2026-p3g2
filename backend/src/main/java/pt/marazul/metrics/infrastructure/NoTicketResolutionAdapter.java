package pt.marazul.metrics.infrastructure;

import pt.marazul.metrics.application.TicketResolutionPort;

import java.time.Instant;

public class NoTicketResolutionAdapter implements TicketResolutionPort {
    @Override
    public TicketResolution closedBetween(Instant fromInclusive, Instant toExclusive) {
        throw new UnsupportedOperationException();
    }
}
