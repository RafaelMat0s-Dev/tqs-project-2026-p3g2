package pt.marazul.trip.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pt.marazul.trip.application.ReturnTripNotFound;
import pt.marazul.trip.application.TripOperationsService;
import pt.marazul.trip.application.TripService;
import pt.marazul.trip.domain.Trip;
import pt.marazul.trip.domain.TripReturn;

import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** US-E8-03: viagens em curso e fecho forçado, só para o coordenador de operações. */
@RestController
@RequestMapping("/api/trips")
@Tag(name = "Operação das viagens", description = "Viagens em curso e fecho forçado de uma viagem abandonada (US-E8-03). Só o operador (coordenador), com a sessão da equipa. O encargo calcula-se até ao instante do fecho com a versão do contrato da reserva (BR9 a BR11) e a bicicleta passa a «Em manutenção» se tiver um bilhete aberto (BR16).")
@SecurityRequirement(name = "staffSession")
public class TripOperationsController {
    private static final String COORDINATOR_ONLY = "hasRole('COORDINATOR')";

    private final TripOperationsService operations;
    private final TripService trips;

    public TripOperationsController(TripOperationsService operations, TripService trips) {
        this.operations = operations;
        this.trips = trips;
    }

    @Operation(summary = "Listar as viagens em curso",
            description = "Viagens ainda sem devolução, da mais antiga para a mais recente, com o tempo decorrido em `elapsedSeconds` para o operador encontrar as viagens abandonadas.")
    @ApiResponse(responseCode = "200", description = "Viagens em curso")
    @ApiResponse(responseCode = "401", description = "Sem sessão da equipa: faça login em POST /api/auth/login")
    @ApiResponse(responseCode = "403", description = "Só o operador (coordenador) vê as viagens em curso")
    @GetMapping("/in-progress")
    @PreAuthorize(COORDINATOR_ONLY)
    public List<TripInProgressResponse> inProgress() {
        return operations.inProgress().stream().map(TripInProgressResponse::from).toList();
    }

    @Operation(summary = "Fazer o fecho forçado de uma viagem",
            description = "Encerra uma viagem abandonada sem hub de devolução (`hubCode` é `null`). O encargo conta até ao instante do fecho e é cobrado como numa devolução normal (BR9 a BR11); a bicicleta passa a «Em manutenção» se tiver um bilhete aberto, senão fica «Disponível» (BR16).")
    @ApiResponse(responseCode = "200", description = "Viagem encerrada, com o encargo")
    @ApiResponse(responseCode = "401", description = "Sem sessão da equipa: faça login em POST /api/auth/login")
    @ApiResponse(responseCode = "403", description = "Só o operador (coordenador) pode fazer o fecho forçado, ou falta o cabeçalho CSRF")
    @ApiResponse(responseCode = "404", description = "Viagem não encontrada")
    @ApiResponse(responseCode = "409", description = "A viagem já tinha terminado (Problem Details com `rule` TRIP_ALREADY_RETURNED)")
    @PostMapping("/{id}/forced-close")
    @PreAuthorize(COORDINATOR_ONLY)
    public TripController.TripReturnResponse forceClose(@PathVariable UUID id) {
        TripReturn closed = operations.forceClose(id);
        return TripController.TripReturnResponse.from(closed, trips.settlementOf(closed.tripId()).orElse(null));
    }

    @ExceptionHandler(ReturnTripNotFound.class)
    ProblemDetail tripNotFound(ReturnTripNotFound exception, HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, exception.getMessage());
        problem.setType(URI.create("urn:marazul:erro:nao-encontrado"));
        problem.setTitle("Viagem não encontrada");
        problem.setInstance(URI.create(request.getRequestURI()));
        return problem;
    }

    public record TripInProgressResponse(UUID id, String vehicleCode, String originHubCode, String destinationCode,
                                         Instant startedAt, long elapsedSeconds) {
        static TripInProgressResponse from(TripOperationsService.TripInProgress item) {
            Trip trip = item.trip();
            return new TripInProgressResponse(trip.id(), trip.vehicleCode(), trip.originHubCode(),
                    trip.destinationCode(), trip.startedAt(), item.elapsed().toSeconds());
        }
    }
}
