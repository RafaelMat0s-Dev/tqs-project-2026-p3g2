package pt.marazul.telemetry.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import pt.marazul.telemetry.application.TelemetryIngestionService;

import java.time.Instant;

@RestController
@RequestMapping("/api/telemetry/vehicles")
@Tag(name = "Telemetria", description = "Último estado conhecido de cada bicicleta, recebido por MQTT do simulador ou do dispositivo. As leituras entram pelo broker, não por esta API; aqui só se lê. Hoje este endpoint não exige sessão.")
public class TelemetryController {
    private final TelemetryIngestionService service;

    public TelemetryController(TelemetryIngestionService service) {
        this.service = service;
    }

    @GetMapping("/{code}")
    @Operation(summary = "Último estado de uma bicicleta",
            description = "Devolve a leitura mais recente (bateria, bloqueio, hub, choque) e a hora em que a bicicleta a enviou. O atraso entre essa hora e a de receção é o indicador SLO3/SLO4 das métricas técnicas.",
            parameters = {@Parameter(name = "code", in = ParameterIn.PATH, description = "Código da bicicleta, no formato B-NN ou B-NNN", example = "B-17")})
    @ApiResponse(responseCode = "200", description = "Último estado conhecido")
    @ApiResponse(responseCode = "404", description = "Ainda não há leituras para esta bicicleta")
    public VehicleStateResponse state(@PathVariable String code) {
        return service.latest(code)
                .map(reading -> new VehicleStateResponse(reading.vehicleCode(), reading.batteryPercentage(),
                        reading.locked(), reading.hubId(), reading.shock(), reading.originAt()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Não há telemetria para o veículo " + code + "."));
    }

    @Schema(description = "Último estado de uma bicicleta")
    public record VehicleStateResponse(@Schema(description = "Código da bicicleta (B-NN)") String vehicleCode, @Schema(description = "Bateria, de 0 a 100 %") int batteryPercentage, @Schema(description = "`true` se a bicicleta está bloqueada numa doca") boolean locked, @Schema(description = "Código do hub onde está estacionada; `null` se está em viagem") String hubId,
                                       @Schema(description = "`true` se a última leitura assinalou um choque (gera um alerta, ver Alertas de choque)") boolean shock, @Schema(description = "Instante em que a bicicleta emitiu a leitura (UTC)") Instant lastReadingAt) { }
}
