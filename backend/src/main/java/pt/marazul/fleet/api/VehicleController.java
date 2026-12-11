package pt.marazul.fleet.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.net.URI;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pt.marazul.fleet.application.VehicleNotFound;

@RestController
@RequestMapping("/api/vehicles")
@Tag(name = "Frota", description = "Registo e ciclo de vida das bicicletas (US-E4-01) e a listagem do painel da frota (US-E4-02). Estados: DISABLED, AVAILABLE, RESERVED, IN_USE, MAINTENANCE e RETIRED; uma bicicleta abatida não volta atrás.")
@SecurityRequirement(name = "staffSession")
@PreAuthorize("hasAnyRole('COORDINATOR','TECHNICIAN')")
public class VehicleController {
    private final FleetApi fleet;

    public VehicleController(FleetApi fleet) {
        this.fleet = fleet;
    }

    @PostMapping
    @Operation(summary = "Registar uma bicicleta",
            description = "A bicicleta nasce `DISABLED`: ainda não aparece na pesquisa. O código tem o formato B-NN ou B-NNN e é único. O hub de base tem de existir na rede.")
    @ApiResponse(responseCode = "201", description = "Bicicleta registada; o `Location` aponta para ela")
    @ApiResponse(responseCode = "400", description = "Pedido inválido: corpo mal formado ou campo obrigatório em falta (Problem Details com os campos em erro)")
    @ApiResponse(responseCode = "401", description = "Sem sessão da equipa: faça login em POST /api/auth/login")
    @ApiResponse(responseCode = "403", description = "Só coordenação e técnicos, ou falta o cabeçalho CSRF")
    @ApiResponse(responseCode = "409", description = "Código já existente (VEHICLE_CODE)")
    public ResponseEntity<VehicleView> register(@Valid @RequestBody RegisterVehicleRequest request) {
        VehicleView view = fleet.register(request.code(), request.type(), request.baseHubCode());
        return ResponseEntity.created(URI.create("/api/vehicles/" + view.id())).body(view);
    }

    @PatchMapping("/{id}/activate")
    @Operation(summary = "Ativar uma bicicleta",
            description = "Passa a `AVAILABLE`, só a partir de `DISABLED` ou `MAINTENANCE`; a partir daí entra na pesquisa se tiver bateria (BR1).",
            parameters = {@Parameter(name = "id", in = ParameterIn.PATH, description = "Identificador da bicicleta", example = "0f6e3a2b-7c1d-4b58-a9e4-3d2c1b0a9f88")})
    @ApiResponse(responseCode = "200", description = "Bicicleta ativada")
    @ApiResponse(responseCode = "401", description = "Sem sessão da equipa: faça login em POST /api/auth/login")
    @ApiResponse(responseCode = "403", description = "Só coordenação e técnicos, ou falta o cabeçalho CSRF")
    @ApiResponse(responseCode = "404", description = "Bicicleta não encontrada")
    @ApiResponse(responseCode = "409", description = "O estado mudou entretanto (VEHICLE_STATE_CHANGED); tente de novo")
    @ApiResponse(responseCode = "422", description = "Transição inválida (VEHICLE_LIFECYCLE)")
    public VehicleView activate(@PathVariable UUID id) {
        return fleet.activate(id);
    }

    @PatchMapping("/{id}/deactivate")
    @Operation(summary = "Desativar uma bicicleta",
            description = "Passa de `AVAILABLE` a `DISABLED`: sai da pesquisa sem ser abatida. Uma bicicleta reservada, em viagem ou em manutenção não se desativa.",
            parameters = {@Parameter(name = "id", in = ParameterIn.PATH, description = "Identificador da bicicleta", example = "0f6e3a2b-7c1d-4b58-a9e4-3d2c1b0a9f88")})
    @ApiResponse(responseCode = "200", description = "Bicicleta desativada")
    @ApiResponse(responseCode = "401", description = "Sem sessão da equipa: faça login em POST /api/auth/login")
    @ApiResponse(responseCode = "403", description = "Só coordenação e técnicos, ou falta o cabeçalho CSRF")
    @ApiResponse(responseCode = "404", description = "Bicicleta não encontrada")
    @ApiResponse(responseCode = "409", description = "O estado mudou entretanto (VEHICLE_STATE_CHANGED); tente de novo")
    @ApiResponse(responseCode = "422", description = "Transição inválida (VEHICLE_LIFECYCLE)")
    public VehicleView deactivate(@PathVariable UUID id) {
        return fleet.deactivate(id);
    }

    @PatchMapping("/{id}/retire")
    @Operation(summary = "Abater uma bicicleta",
            description = "Estado final: só se abate uma bicicleta `DISABLED` ou `MAINTENANCE`, e não volta a ativar-se.",
            parameters = {@Parameter(name = "id", in = ParameterIn.PATH, description = "Identificador da bicicleta", example = "0f6e3a2b-7c1d-4b58-a9e4-3d2c1b0a9f88")})
    @ApiResponse(responseCode = "200", description = "Bicicleta abatida")
    @ApiResponse(responseCode = "401", description = "Sem sessão da equipa: faça login em POST /api/auth/login")
    @ApiResponse(responseCode = "403", description = "Só coordenação e técnicos, ou falta o cabeçalho CSRF")
    @ApiResponse(responseCode = "404", description = "Bicicleta não encontrada")
    @ApiResponse(responseCode = "409", description = "O estado mudou entretanto (VEHICLE_STATE_CHANGED); tente de novo")
    @ApiResponse(responseCode = "422", description = "Transição inválida (VEHICLE_LIFECYCLE)")
    public VehicleView retire(@PathVariable UUID id) {
        return fleet.retire(id);
    }

    @Operation(summary = "Listar as bicicletas (painel da frota)",
            description = "Devolve a frota com o estado e a última bateria conhecida. Todos os filtros são opcionais e combinam-se. `lowBattery=true` devolve só as bicicletas com bateria abaixo do mínimo do contrato em vigor (BR1); uma bicicleta sem leitura conta como 0 %.",
            parameters = {@Parameter(name = "status", in = ParameterIn.QUERY, description = "Filtra por estado: DISABLED, AVAILABLE, RESERVED, IN_USE, MAINTENANCE ou RETIRED", example = "AVAILABLE"), @Parameter(name = "hub", in = ParameterIn.QUERY, description = "Filtra pelo código do hub de base", example = "hotel-alvina-mar"), @Parameter(name = "lowBattery", in = ParameterIn.QUERY, description = "`true` mostra só as de bateria abaixo do mínimo do contrato; por omissão `false`", example = "false")})
    @ApiResponse(responseCode = "200", description = "Bicicletas (pode ser lista vazia)")
    @ApiResponse(responseCode = "401", description = "Sem sessão da equipa: faça login em POST /api/auth/login")
    @ApiResponse(responseCode = "403", description = "Só coordenação e técnicos")
    @GetMapping
    public List<VehicleView> list(@RequestParam Optional<VehicleView.Status> status,
            @RequestParam Optional<String> hub, @RequestParam(defaultValue = "false") boolean lowBattery) {
        return fleet.list(status, hub, lowBattery);
    }

    @GetMapping("/low-battery-threshold")
    @Operation(summary = "Limiar de bateria baixa do painel",
            description = "É o mínimo de bateria do contrato em vigor (BR1): abaixo dele a bicicleta não se reserva. O painel usa-o para pintar as bicicletas a carregar; não está fixo no código.")
    @ApiResponse(responseCode = "200", description = "Limiar em %")
    @ApiResponse(responseCode = "401", description = "Sem sessão da equipa: faça login em POST /api/auth/login")
    @ApiResponse(responseCode = "403", description = "Só coordenação e técnicos")
    public LowBatteryThresholdView lowBatteryThreshold() {
        return new LowBatteryThresholdView(fleet.lowBatteryThreshold());
    }

    @ExceptionHandler(VehicleNotFound.class)
    ProblemDetail notFound(VehicleNotFound exception, HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, exception.getMessage());
        problem.setTitle("Veículo não encontrado");
        problem.setInstance(URI.create(request.getRequestURI()));
        return problem;
    }

    @Schema(description = "Pedido para registar uma bicicleta")
    public record RegisterVehicleRequest(@Schema(description = "Código da bicicleta, B-NN ou B-NNN, único na frota") @NotNull @Pattern(regexp = "B-\\d{2,3}") String code,
            @Schema(description = "Tipo da bicicleta (máximo 32 caracteres); é o valor do filtro `type` da pesquisa") @NotBlank @Size(max = 32) String type, @Schema(description = "Código do hub onde a bicicleta fica estacionada (máximo 64 caracteres)") @NotBlank @Size(max = 64) String baseHubCode) { }
}
