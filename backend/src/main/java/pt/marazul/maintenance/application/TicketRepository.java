package pt.marazul.maintenance.application;

import pt.marazul.maintenance.domain.Ticket;

import java.util.List;
import java.util.UUID;

public interface TicketRepository {
    void save(Ticket ticket);

    boolean hasOpenTicketFor(UUID vehicleId);

    List<Ticket> findOpenOrderedByDeadline();
}
