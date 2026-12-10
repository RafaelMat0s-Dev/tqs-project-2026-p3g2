package pt.marazul.maintenance.application;

import java.util.UUID;

public class TicketNotFound extends RuntimeException {
    public TicketNotFound(UUID ticketId) {
        super("O bilhete " + ticketId + " não existe ou já está fechado.");
    }
}
