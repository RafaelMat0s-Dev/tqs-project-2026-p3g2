package pt.marazul.maintenance.domain;

import java.time.Instant;
import java.time.ZoneId;
import java.util.UUID;

public record Ticket(UUID id, UUID vehicleId, String vehicleCode, Severity severity, String description,
        Instant openedAt, Instant deadline, TicketState state, Technician assignee) {

    private static final int MAX_DESCRIPTION = 500;

    public static Ticket open(UUID id, UUID vehicleId, String vehicleCode, Severity severity, String description,
            Instant openedAt, int slaHours, ZoneId zone) {
        if (description == null || description.isBlank() || description.length() > MAX_DESCRIPTION) {
            throw new IllegalArgumentException("A descrição da avaria deve ter entre 1 e " + MAX_DESCRIPTION + " caracteres.");
        }
        Instant deadline = OperatingHoursDeadline.add(openedAt, slaHours, zone);
        return new Ticket(id, vehicleId, vehicleCode, severity, description, openedAt, deadline, TicketState.OPEN, null);
    }

    public Ticket assignTo(Technician technician) {
        return new Ticket(id, vehicleId, vehicleCode, severity, description, openedAt, deadline, state, technician);
    }

    public boolean overdue(Instant now) {
        return state == TicketState.OPEN && now.isAfter(deadline);
    }
}
