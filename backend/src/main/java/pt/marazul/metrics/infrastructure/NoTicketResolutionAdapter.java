package pt.marazul.metrics.infrastructure;

import pt.marazul.metrics.application.TicketResolutionPort;

import java.time.Instant;

public class NoTicketResolutionAdapter implements TicketResolutionPort {
    @Override
    public TicketResolution closedBetween(Instant fromInclusive, Instant toExclusive) {
        // shortcut: sem fecho de bilhetes até à SCRUM-40, ligar ao maintenance.api quando existir
        return new TicketResolution(0, 0);
    }
}
