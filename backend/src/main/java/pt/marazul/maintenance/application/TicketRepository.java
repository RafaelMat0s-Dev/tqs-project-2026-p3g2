package pt.marazul.maintenance.application;

import pt.marazul.maintenance.domain.Ticket;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TicketRepository {
    void save(Ticket ticket);

    boolean hasOpenTicketFor(UUID vehicleId);

    List<Ticket> findOpenOrderedByDeadline();

    Optional<Ticket> findOpenById(UUID id);

    void updateAssignee(Ticket ticket);

    List<Ticket> findOpenAssignedTo(UUID technicianId);
}
