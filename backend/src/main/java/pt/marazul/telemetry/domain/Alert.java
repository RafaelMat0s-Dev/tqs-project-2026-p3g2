package pt.marazul.telemetry.domain;

import java.time.Instant;
import java.util.UUID;
import pt.marazul.shared.domain.BusinessRuleConflict;

public record Alert(UUID id, String vehicleCode, String hubId, Instant detectedAt,
                    String acknowledgedBy, Instant acknowledgedAt) {

    public static final String ACKNOWLEDGED_RULE = "ALERT_ACKNOWLEDGED";
    public static final String ACKNOWLEDGED_MESSAGE = "O alerta já foi confirmado.";

    public Alert {
        if (vehicleCode == null || vehicleCode.isBlank()) {
            throw new IllegalArgumentException("O código da bicicleta é obrigatório.");
        }
        if (detectedAt == null) {
            throw new IllegalArgumentException("O instante da deteção é obrigatório.");
        }
    }

    public static Alert open(UUID id, String vehicleCode, String hubId, Instant detectedAt) {
        return new Alert(id, vehicleCode, hubId, detectedAt, null, null);
    }

    public boolean isOpen() {
        return acknowledgedAt == null;
    }

    public Alert acknowledge(String by, Instant at) {
        if (by == null || by.isBlank()) {
            throw new IllegalArgumentException("Quem confirma é obrigatório.");
        }
        if (!isOpen()) {
            throw new BusinessRuleConflict(ACKNOWLEDGED_RULE, ACKNOWLEDGED_MESSAGE);
        }
        return new Alert(id, vehicleCode, hubId, detectedAt, by, at);
    }
}
