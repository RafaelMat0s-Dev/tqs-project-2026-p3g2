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

    boolean updateAssignee(Ticket ticket);

    boolean close(Ticket closed);

    List<Ticket> findOpenAssignedTo(UUID technicianId);
}
