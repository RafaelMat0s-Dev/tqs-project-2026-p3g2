package pt.marazul.fleet.api;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;
import pt.marazul.fleet.domain.Vehicle;

@Schema(description = "Bicicleta da frota")
public record VehicleView(@Schema(description = "Identificador da bicicleta; é o `vehicleId` dos pedidos de reserva") UUID id, @Schema(description = "Código visível (B-NN)") String code, @Schema(description = "Tipo da bicicleta") String type, @Schema(description = "Código do hub de base") String baseHubCode, @Schema(description = "Estado no ciclo de vida: DISABLED, AVAILABLE, RESERVED, IN_USE, MAINTENANCE ou RETIRED") Status status,
        @Schema(description = "Bateria da última leitura, de 0 a 100 %; `null` se nunca enviou") Integer batteryPercentage, @Schema(description = "Instante da última leitura (UTC); `null` se nunca enviou") Instant lastReadingAt) {

    public enum Status { DISABLED, AVAILABLE, RESERVED, IN_USE, MAINTENANCE, RETIRED }

    static VehicleView of(Vehicle v) {
        return new VehicleView(v.id(), v.code(), v.type(), v.baseHubCode(),
                Status.valueOf(v.status().name()), v.batteryPercentage(), v.lastReadingAt());
    }
}
