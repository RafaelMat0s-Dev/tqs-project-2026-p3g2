package pt.marazul.maintenance.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.marazul.maintenance.domain.Severity;
import pt.marazul.maintenance.domain.Technician;
import pt.marazul.maintenance.domain.Ticket;
import pt.marazul.shared.domain.BusinessRuleConflict;
import pt.marazul.shared.domain.BusinessRuleViolation;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class TicketService {
    private final TicketRepository repository;
    private final MaintenanceFleet fleet;
    private final SlaHours slaHours;
    private final TicketEvents events;
    private final TechnicianDirectory technicians;
    private final Clock clock;

    public TicketService(TicketRepository repository, MaintenanceFleet fleet, SlaHours slaHours,
            TicketEvents events, TechnicianDirectory technicians, Clock clock) {
        this.repository = repository;
        this.fleet = fleet;
        this.slaHours = slaHours;
        this.events = events;
        this.technicians = technicians;
        this.clock = clock;
    }

    @Transactional
    public Ticket open(String vehicleCode, Severity severity, String description) {
        FleetVehicle vehicle = fleet.findByCode(vehicleCode)
                .orElseThrow(() -> new TicketVehicleNotFound(vehicleCode));
        if (repository.hasOpenTicketFor(vehicle.id())) {
            throw new BusinessRuleConflict("TICKET_ALREADY_OPEN",
                    "A bicicleta " + vehicle.code() + " já tem um bilhete aberto.");
        }
        Ticket ticket = Ticket.open(UUID.randomUUID(), vehicle.id(), vehicle.code(), severity, description,
                clock.instant(), slaHours.hoursFor(severity), clock.getZone());
        repository.save(ticket);
        events.opened(ticket);
        fleet.takeOutOfService(vehicle.id());
        return ticket;
    }

    public List<ListedTicket> listOpen() {
        Instant now = clock.instant();
        return repository.findOpenOrderedByDeadline().stream()
                .map(ticket -> new ListedTicket(ticket, ticket.overdue(now)))
                .toList();
    }

    @Transactional
    public ListedTicket assign(UUID ticketId, UUID technicianId) {
        Ticket ticket = repository.findOpenById(ticketId).orElseThrow(() -> new TicketNotFound(ticketId));
        Technician technician = technicians.findActive(technicianId)
                .orElseThrow(() -> new BusinessRuleViolation("ASSIGNEE_NOT_TECHNICIAN",
                        "Só se pode atribuir um bilhete a um técnico ativo."));
        Ticket assigned = ticket.assignTo(technician);
        if (!repository.updateAssignee(assigned)) {
            throw new TicketNotFound(ticketId);
        }
        return new ListedTicket(assigned, assigned.overdue(clock.instant()));
    }

    @Transactional
    public Ticket close(UUID ticketId, String technicianEmail, String resolution) {
        Technician technician = technicians.findActiveByEmail(technicianEmail)
                .orElseThrow(() -> new TicketNotFound(ticketId));
        Ticket ticket = repository.findOpenById(ticketId)
                .filter(t -> t.assignee() != null && t.assignee().id().equals(technician.id()))
                .orElseThrow(() -> new TicketNotFound(ticketId));
        Ticket closed = ticket.close(resolution, clock.instant());
        if (!repository.close(closed)) {
            throw new TicketNotFound(ticketId);
        }
        fleet.returnToService(closed.vehicleId());
        return closed;
    }

    public List<Technician> technicians() {
        return technicians.active();
    }

    public List<ListedTicket> listMine(String email) {
        Instant now = clock.instant();
        return technicians.findActiveByEmail(email)
                .map(technician -> repository.findOpenAssignedTo(technician.id()).stream()
                        .map(ticket -> new ListedTicket(ticket, ticket.overdue(now))).toList())
                .orElse(List.of());
    }
}
