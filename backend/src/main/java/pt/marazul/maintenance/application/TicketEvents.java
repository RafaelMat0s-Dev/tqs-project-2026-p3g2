package pt.marazul.maintenance.application;

import pt.marazul.maintenance.domain.Ticket;

public interface TicketEvents {
    void opened(Ticket ticket);
}
