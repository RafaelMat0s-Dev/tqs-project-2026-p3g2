package pt.marazul.maintenance.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.marazul.maintenance.domain.Severity;
import pt.marazul.maintenance.domain.Ticket;
import pt.marazul.shared.domain.BusinessRuleConflict;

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
    private final Clock clock;

    public TicketService(TicketRepository repository, MaintenanceFleet fleet, SlaHours slaHours,
            TicketEvents events, Clock clock) {
        this.repository = repository;
        this.fleet = fleet;
        this.slaHours = slaHours;
        this.events = events;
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
}
