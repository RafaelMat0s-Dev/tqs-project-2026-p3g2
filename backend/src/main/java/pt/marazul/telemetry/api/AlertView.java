package pt.marazul.telemetry.api;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;
import pt.marazul.telemetry.domain.Alert;

@Schema(description = "Alerta de choque")
public record AlertView(@Schema(description = "Identificador do alerta") UUID id, @Schema(description = "Bicicleta que assinalou o choque") String vehicleCode, @Schema(description = "Hub onde estava estacionada; `null` se estava em viagem") String hubId, @Schema(description = "Sempre `CRITICAL`: um choque tira a bicicleta da pesquisa até ser verificada") String severity, @Schema(description = "Instante da leitura que assinalou o choque (UTC)") Instant detectedAt,
        @Schema(description = "Conta que confirmou; `null` enquanto por confirmar") String acknowledgedBy, @Schema(description = "Instante da confirmação (UTC); `null` enquanto por confirmar") Instant acknowledgedAt) {

    static AlertView of(Alert alert) {
        return new AlertView(alert.id(), alert.vehicleCode(), alert.hubId(), "CRITICAL", alert.detectedAt(),
                alert.acknowledgedBy(), alert.acknowledgedAt());
    }
}
