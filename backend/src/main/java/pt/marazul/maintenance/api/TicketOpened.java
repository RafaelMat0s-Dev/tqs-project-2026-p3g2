package pt.marazul.maintenance.api;

import java.time.Instant;
import java.util.UUID;

public record TicketOpened(UUID ticketId, UUID vehicleId, String vehicleCode, String severity, Instant openedAt,
        Instant deadline) {
}
