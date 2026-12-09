package pt.marazul.telemetry.api;

import java.time.Instant;
import java.util.UUID;
import pt.marazul.telemetry.domain.Alert;

public record AlertView(UUID id, String vehicleCode, String hubId, String severity, Instant detectedAt,
        String acknowledgedBy, Instant acknowledgedAt) {

    static AlertView of(Alert alert) {
        return new AlertView(alert.id(), alert.vehicleCode(), alert.hubId(), "CRITICAL", alert.detectedAt(),
                alert.acknowledgedBy(), alert.acknowledgedAt());
    }
}
