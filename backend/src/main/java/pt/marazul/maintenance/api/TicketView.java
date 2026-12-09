package pt.marazul.maintenance.api;

import java.time.Instant;
import java.util.UUID;
import pt.marazul.maintenance.application.ListedTicket;
import pt.marazul.maintenance.domain.Severity;
import pt.marazul.maintenance.domain.Ticket;
import pt.marazul.maintenance.domain.TicketState;

public record TicketView(UUID id, String vehicleCode, Severity severity, String description, Instant openedAt,
        Instant deadline, TicketState state, boolean overdue) {

    static TicketView of(Ticket ticket, boolean overdue) {
        return new TicketView(ticket.id(), ticket.vehicleCode(), ticket.severity(), ticket.description(),
                ticket.openedAt(), ticket.deadline(), ticket.state(), overdue);
    }

    static TicketView of(ListedTicket listed) {
        return of(listed.ticket(), listed.overdue());
    }
}
