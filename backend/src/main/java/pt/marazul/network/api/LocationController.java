package pt.marazul.network.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pt.marazul.network.application.LocationNotFound;
import pt.marazul.network.application.LocationService;
import pt.marazul.network.domain.Location;

import java.net.URI;
import java.util.List;

@RestController
@Tag(name = "Rede de locais", description = "Hubs (com docas, aceitam devoluções) e pontos de interesse (sem docas, só se visitam) que formam a rede (US-E3-01, BR12). Os troços entre locais estão em «Troços da rede».")
@SecurityRequirement(name = "staffSession")
@SecurityRequirement(name = "guestBearer")
public class LocationController {
    private final LocationService service;

    public LocationController(LocationService service) {
        this.service = service;
    }

    @PostMapping("/api/hubs")
    @Operation(summary = "Registar um hub",
            description = "Cria um hub com o código, nome, coordenadas e número de docas. O código é o identificador usado em todo o sistema (pesquisa, reserva, devolução) e não se altera depois. Um hub precisa de pelo menos uma doca (BR12).")
    @ApiResponse(responseCode = "201", description = "Hub registado")
    @ApiResponse(responseCode = "400", description = "Pedido inválido: corpo mal formado ou campo obrigatório em falta (Problem Details com os campos em erro)")
    @ApiResponse(responseCode = "401", description = "Sem sessão da equipa: faça login em POST /api/auth/login")
    @ApiResponse(responseCode = "403", description = "Só coordenação e técnicos, ou falta o cabeçalho CSRF")
    @ApiResponse(responseCode = "409", description = "Já existe um local com este código (LOCATION_EXISTS)")
    @ApiResponse(responseCode = "422", description = "Regra violada, por exemplo hub sem docas (BR12)")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('COORDINATOR', 'TECHNICIAN')")
    public LocationView createHub(@Valid @RequestBody CreateHubRequest request) {
        return LocationView.of(service.register(
                Location.hub(request.code(), request.name(), request.latitude(), request.longitude(), request.docks())));
    }

    @PostMapping("/api/points-of-interest")
    @Operation(summary = "Registar um ponto de interesse",
            description = "Cria um local de visita sem docas: não aceita devoluções, por isso a viagem tem de voltar a um hub. A autonomia exigida para lá chegar e voltar segue as regras BR4 e BR5.")
    @ApiResponse(responseCode = "201", description = "Ponto de interesse registado")
    @ApiResponse(responseCode = "400", description = "Pedido inválido: corpo mal formado ou campo obrigatório em falta (Problem Details com os campos em erro)")
    @ApiResponse(responseCode = "401", description = "Sem sessão da equipa: faça login em POST /api/auth/login")
    @ApiResponse(responseCode = "403", description = "Só coordenação e técnicos, ou falta o cabeçalho CSRF")
    @ApiResponse(responseCode = "409", description = "Já existe um local com este código (LOCATION_EXISTS)")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('COORDINATOR', 'TECHNICIAN')")
    public LocationView createPointOfInterest(@Valid @RequestBody CreatePointOfInterestRequest request) {
        return LocationView.of(service.register(
                Location.pointOfInterest(request.code(), request.name(), request.latitude(), request.longitude())));
    }

    @PatchMapping("/api/hubs/{code}/capacity")
    @Operation(summary = "Alterar o número de docas de um hub",
            description = "Atualiza a capacidade do hub e devolve-o com as docas livres já recalculadas. O novo valor tem de ser pelo menos 1 e não pode ficar abaixo do número de bicicletas estacionadas no hub (BR12). O código do hub não se altera.",
            parameters = {@Parameter(name = "code", in = ParameterIn.PATH, description = "Código do hub", example = "hotel-alvina-mar")})
    @ApiResponse(responseCode = "200", description = "Hub com a nova capacidade")
    @ApiResponse(responseCode = "400", description = "Pedido inválido: corpo mal formado ou campo obrigatório em falta (Problem Details com os campos em erro)")
    @ApiResponse(responseCode = "401", description = "Sem sessão da equipa: faça login em POST /api/auth/login")
    @ApiResponse(responseCode = "403", description = "Só administradora e gestora do cliente, ou falta o cabeçalho CSRF")
    @ApiResponse(responseCode = "404", description = "Não existe nenhum hub com esse código")
    @ApiResponse(responseCode = "422", description = "Regra violada (Problem Details com `rule`): capacidade abaixo de 1, abaixo das bicicletas estacionadas, ou local que não é um hub (BR12)")
    @PreAuthorize("hasAnyRole('ADMINISTRATOR', 'CLIENT_MANAGER')")
    public LocationView updateCapacity(@PathVariable String code,
                                       @Valid @RequestBody UpdateHubCapacityRequest request) {
        return LocationView.of(service.updateCapacity(code, request.docks()));
    }

    @GetMapping("/api/locations")
    @Operation(summary = "Listar a rede de locais",
            description = "Devolve todos os hubs e pontos de interesse. `docks` e `acceptsReturns` só fazem sentido nos hubs; `freeDocks` só vem preenchido quando o endpoint que o devolve conhece a ocupação.")
    @ApiResponse(responseCode = "200", description = "Locais da rede")
    @ApiResponse(responseCode = "401", description = "Sem sessão: entre como hóspede (POST /api/auth/guest) ou como equipa (POST /api/auth/login)")
    public List<LocationView> network() {
        return service.network().stream().map(LocationView::of).toList();
    }

    @ExceptionHandler(LocationNotFound.class)
    ProblemDetail notFound(LocationNotFound exception, HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, exception.getMessage());
        problem.setTitle("Local não encontrado");
        problem.setInstance(URI.create(request.getRequestURI()));
        return problem;
    }

    @Schema(description = "Pedido para alterar a capacidade de um hub")
    public record UpdateHubCapacityRequest(@Schema(description = "Novo número de docas; pelo menos 1 e nunca abaixo das bicicletas já estacionadas no hub (BR12)") @NotNull Integer docks) {
    }

    @Schema(description = "Pedido para registar um hub")
    public record CreateHubRequest(
            @Schema(description = "Código do hub, único na rede, em minúsculas e com hífenes (ex.: hotel-alvina-mar)") @NotNull String code,
            @Schema(description = "Nome para mostrar") @NotNull String name,
            @Schema(description = "Latitude em graus decimais (WGS84)") @NotNull Double latitude,
            @Schema(description = "Longitude em graus decimais (WGS84)") @NotNull Double longitude,
            @Schema(description = "Número de docas; pelo menos 1 (BR12)") @NotNull Integer docks) {
    }

    @Schema(description = "Pedido para registar um ponto de interesse")
    public record CreatePointOfInterestRequest(
            @Schema(description = "Código do ponto de interesse, único na rede") @NotNull String code,
            @Schema(description = "Nome para mostrar") @NotNull String name,
            @Schema(description = "Latitude em graus decimais (WGS84)") @NotNull Double latitude,
            @Schema(description = "Longitude em graus decimais (WGS84)") @NotNull Double longitude) {
    }
}
