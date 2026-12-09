package pt.marazul.maintenance.application;

import pt.marazul.maintenance.domain.Ticket;

public record ListedTicket(Ticket ticket, boolean overdue) {
}
