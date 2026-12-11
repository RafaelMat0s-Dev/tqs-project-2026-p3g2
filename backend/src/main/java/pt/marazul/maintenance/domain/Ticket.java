package pt.marazul.maintenance.domain;

import java.time.Instant;
import java.time.ZoneId;
import java.util.UUID;

public record Ticket(UUID id, UUID vehicleId, String vehicleCode, Severity severity, String description,
        Instant openedAt, Instant deadline, TicketState state, Technician assignee,
        Instant closedAt, String resolution) {

    private static final int MAX_DESCRIPTION = 500;

    public static Ticket open(UUID id, UUID vehicleId, String vehicleCode, Severity severity, String description,
            Instant openedAt, int slaHours, ZoneId zone) {
        if (description == null || description.isBlank() || description.length() > MAX_DESCRIPTION) {
            throw new IllegalArgumentException("A descrição da avaria deve ter entre 1 e " + MAX_DESCRIPTION + " caracteres.");
        }
        Instant deadline = OperatingHoursDeadline.add(openedAt, slaHours, zone);
        return new Ticket(id, vehicleId, vehicleCode, severity, description, openedAt, deadline, TicketState.OPEN, null, null, null);
    }

    public Ticket assignTo(Technician technician) {
        if (state != TicketState.OPEN) {
            throw new IllegalStateException("Só é possível atribuir um bilhete aberto.");
        }
        return new Ticket(id, vehicleId, vehicleCode, severity, description, openedAt, deadline, state, technician,
                closedAt, resolution);
    }

    public Ticket close(String resolution, Instant at) {
        if (resolution == null || resolution.isBlank() || resolution.length() > MAX_DESCRIPTION) {
            throw new IllegalArgumentException(
                    "A descrição do trabalho feito deve ter entre 1 e " + MAX_DESCRIPTION + " caracteres.");
        }
        if (state != TicketState.OPEN) {
            throw new IllegalStateException("O bilhete já está fechado.");
        }
        if (assignee == null) {
            throw new IllegalStateException("Só é possível fechar um bilhete atribuído a um técnico.");
        }
        return new Ticket(id, vehicleId, vehicleCode, severity, description, openedAt, deadline, TicketState.CLOSED,
                assignee, at, resolution);
    }

    public boolean onTime() {
        return closedAt != null && !closedAt.isAfter(deadline);
    }

    public boolean overdue(Instant now) {
        return state == TicketState.OPEN && now.isAfter(deadline);
    }
}
