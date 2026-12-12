package pt.marazul.trip.api;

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
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pt.marazul.trip.application.NotTheGuestsHistory;
import pt.marazul.trip.application.NotTheGuestsReservation;
import pt.marazul.trip.application.ReservationNotFound;
import pt.marazul.trip.application.ReturnHubNotFound;
import pt.marazul.trip.application.ReturnRefused;
import pt.marazul.trip.application.ReturnService;
import pt.marazul.trip.application.ReturnTripNotFound;
import pt.marazul.trip.application.TripNotFound;
import pt.marazul.trip.application.TripService;
import pt.marazul.trip.application.UnknownDestination;
import pt.marazul.trip.application.UnlockService;
import pt.marazul.trip.domain.ReturnWarning;
import pt.marazul.trip.domain.Trip;
import pt.marazul.trip.application.TripSettlement;
import pt.marazul.trip.domain.TripCharge;
import pt.marazul.trip.domain.TripHistoryEntry;
import pt.marazul.trip.domain.TripReturn;

import java.math.BigDecimal;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/trips")
@Tag(name = "Viagens", description = "Desbloqueio da bicicleta, estado da viagem e devolução (US-E8-01, US-E8-02, US-E7-02, US-E7-03). Só o hóspede, com o token. O encargo calcula-se com a versão do contrato da reserva (BR10, BR11).")
@SecurityRequirement(name = "guestBearer")
public class TripController {
    private static final int MAX_DESTINATION_CODE_LENGTH = 64;
    private static final String ACCESS_DENIED_TYPE = "urn:marazul:erro:acesso-negado";
    private static final String NOT_FOUND_TYPE = "urn:marazul:erro:nao-encontrado";
    private static final String INVALID_REQUEST_TYPE = "urn:marazul:erro:pedido-invalido";
    private static final String RULE_TYPE = "urn:marazul:erro:regra-de-negocio";

    private final UnlockService unlock;
    private final TripService trips;
    private final ReturnService returns;

    public TripController(UnlockService unlock, TripService trips, ReturnService returns) {
        this.unlock = unlock;
        this.trips = trips;
        this.returns = returns;
    }

    @Operation(summary = "Desbloquear a bicicleta e começar a viagem",
            description = "Só dentro da janela de levantamento da reserva (BR6). Com `destinationCode` de um ponto de interesse sem hub, a viagem só avança se o regresso previsto não passar a hora-limite do contrato (BR5); a bateria mínima para voltar (BR4) fica em `returnRequiredPercentage` e, se a carga descer abaixo dela, a viagem passa a ter um `returnWarning`. Sem `destinationCode` a viagem é livre.")
    @ApiResponse(responseCode = "201", description = "Viagem iniciada")
    @ApiResponse(responseCode = "400", description = "Pedido inválido, ou destino desconhecido")
    @ApiResponse(responseCode = "401", description = "Sem sessão de hóspede válida: faça login em POST /api/auth/guest e envie o token em Authorization: Bearer")
    @ApiResponse(responseCode = "403", description = "A reserva é de outro hóspede, ou falta o cabeçalho CSRF")
    @ApiResponse(responseCode = "404", description = "Reserva não encontrada")
    @ApiResponse(responseCode = "422", description = "Regra violada (Problem Details com `rule`): BR6 janela de levantamento ainda não aberta ou já fechada, BR5 regresso depois da hora-limite")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TripResponse unlock(@Valid @RequestBody UnlockRequest request, Authentication authentication) {
        Trip trip = unlock.unlock(request.reservationId(), authentication.getName(), request.destinationCode());
        return TripResponse.from(trips.describe(trip));
    }

    @GetMapping
    @Operation(summary = "Listar as viagens do hóspede",
            description = "Histórico das viagens do hóspede autenticado, a decorrer e terminadas, cada uma com a duração, o encargo (BR10, BR11) e o valor ainda por cobrar. Numa viagem a decorrer o encargo é uma estimativa até ao momento da consulta. Só se lista o histórico do próprio hóspede: `mine` omitido ou `true`, e `guestId`, se vier, tem de ser o do token.",
            parameters = {@Parameter(name = "mine", in = ParameterIn.QUERY, description = "`true` (por omissão) para o próprio histórico; qualquer outro valor dá 403", example = "true"),
                    @Parameter(name = "guestId", in = ParameterIn.QUERY, description = "Identificador do hóspede; opcional, só aceita o do próprio", example = "2e9b4c71-5a03-4d8e-b6f2-8c1a7d0e3b54")})
    @ApiResponse(responseCode = "200", description = "Viagens do hóspede (lista vazia se ainda não fez nenhuma)")
    @ApiResponse(responseCode = "401", description = "Sem sessão de hóspede válida: faça login em POST /api/auth/guest e envie o token em Authorization: Bearer")
    @ApiResponse(responseCode = "403", description = "Tentou consultar o histórico de outro hóspede")
    public List<TripResponse> list(@RequestParam(name = "mine", required = false) String mine,
                                   @RequestParam(name = "guestId", required = false) String guestId,
                                   Authentication authentication) {
        boolean ownHistory = mine == null || mine.isBlank() || "true".equalsIgnoreCase(mine);
        return trips.listForGuest(authentication.getName(), guestId, ownHistory).stream()
                .map(TripResponse::from)
                .toList();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Ver uma viagem",
            description = "Devolve o estado da viagem. Enquanto decorre, `returnWarning` mostra o aviso de carga se foi emitido (BR4). Depois de devolvida, `tripReturn` traz a duração, o encargo e a liquidação da caução.",
            parameters = {@Parameter(name = "id", in = ParameterIn.PATH, description = "Identificador da viagem", example = "2e9b4c71-5a03-4d8e-b6f2-8c1a7d0e3b54")})
    @ApiResponse(responseCode = "200", description = "Viagem")
    @ApiResponse(responseCode = "401", description = "Sem sessão de hóspede válida: faça login em POST /api/auth/guest e envie o token em Authorization: Bearer")
    @ApiResponse(responseCode = "404", description = "Viagem não encontrada, ou de outro hóspede")
    public TripResponse get(@PathVariable UUID id, Authentication authentication) {
        Trip trip = trips.find(id, authentication.getName());
        return TripResponse.from(trips.describe(trip));
    }

    @PostMapping("/{id}/return")
    @Operation(summary = "Devolver a bicicleta a um hub",
            description = "Termina a viagem, estaciona a bicicleta no hub, calcula o encargo (desbloqueio + minutos iniciados + sobretaxa) e liquida a caução: captura o encargo até ao valor dela, liberta o resto, ou cobra a diferença à parte (BR9, BR10, BR11). Se o hub não tem docas livres (BR12), recusa com 422 e propõe o hub mais próximo com docas livres dentro do raio do contrato (`alternativeHubCode`, `alternativeHubName`, `alternativeHubDistanceMeters`); se não há nenhum, indica o `operatorContact`. Devolver duas vezes a mesma viagem dá 409.",
            parameters = {@Parameter(name = "id", in = ParameterIn.PATH, description = "Identificador da viagem", example = "2e9b4c71-5a03-4d8e-b6f2-8c1a7d0e3b54")})
    @ApiResponse(responseCode = "200", description = "Viagem terminada, com o encargo e a liquidação")
    @ApiResponse(responseCode = "400", description = "Pedido inválido, ou hub desconhecido")
    @ApiResponse(responseCode = "401", description = "Sem sessão de hóspede válida: faça login em POST /api/auth/guest e envie o token em Authorization: Bearer")
    @ApiResponse(responseCode = "403", description = "Falta o cabeçalho CSRF")
    @ApiResponse(responseCode = "404", description = "Viagem não encontrada, ou de outro hóspede")
    @ApiResponse(responseCode = "409", description = "A viagem já foi devolvida (TRIP_ALREADY_RETURNED)")
    @ApiResponse(responseCode = "422", description = "Hub sem docas livres ou que não aceita devoluções (BR12), com o hub alternativo quando existe")
    public TripReturnResponse returnTrip(@PathVariable UUID id, @Valid @RequestBody ReturnRequest request,
                                         Authentication authentication) {
        TripReturn tripReturn = returns.returnTrip(id, authentication.getName(), request.hubCode());
        return TripReturnResponse.from(tripReturn, trips.settlementOf(tripReturn.tripId()).orElse(null));
    }

    @ExceptionHandler(ReturnTripNotFound.class)
    ProblemDetail returnTripNotFound(ReturnTripNotFound exception, HttpServletRequest request) {
        return problem(HttpStatus.NOT_FOUND, NOT_FOUND_TYPE, "Viagem não encontrada", exception, request);
    }

    @ExceptionHandler(ReturnHubNotFound.class)
    ProblemDetail returnHubNotFound(ReturnHubNotFound exception, HttpServletRequest request) {
        return problem(HttpStatus.BAD_REQUEST, INVALID_REQUEST_TYPE, "Pedido inválido", exception, request);
    }

    @ExceptionHandler(ReturnRefused.class)
    ProblemDetail returnRefused(ReturnRefused exception, HttpServletRequest request) {
        ProblemDetail problem = problem(HttpStatus.UNPROCESSABLE_ENTITY, RULE_TYPE, "Regra de negócio violada", exception,
                request);
        problem.setProperty("rule", exception.rule());
        exception.alternative().ifPresent(alternative -> {
            problem.setProperty("alternativeHubCode", alternative.code());
            problem.setProperty("alternativeHubName", alternative.name());
            problem.setProperty("alternativeHubDistanceMeters", alternative.distanceMeters());
        });
        if (exception.operatorContact() != null) {
            problem.setProperty("operatorContact", exception.operatorContact());
        }
        return problem;
    }

    @ExceptionHandler(NotTheGuestsReservation.class)
    ProblemDetail forbidden(NotTheGuestsReservation exception, HttpServletRequest request) {
        return problem(HttpStatus.FORBIDDEN, ACCESS_DENIED_TYPE, "Sem permissão", exception, request);
    }

    @ExceptionHandler(NotTheGuestsHistory.class)
    ProblemDetail historyForbidden(NotTheGuestsHistory exception, HttpServletRequest request) {
        return problem(HttpStatus.FORBIDDEN, ACCESS_DENIED_TYPE, "Acesso negado", exception, request);
    }

    @ExceptionHandler(ReservationNotFound.class)
    ProblemDetail reservationNotFound(ReservationNotFound exception, HttpServletRequest request) {
        return problem(HttpStatus.NOT_FOUND, NOT_FOUND_TYPE, "Reserva não encontrada", exception, request);
    }

    @ExceptionHandler(TripNotFound.class)
    ProblemDetail tripNotFound(TripNotFound exception, HttpServletRequest request) {
        return problem(HttpStatus.NOT_FOUND, NOT_FOUND_TYPE, "Viagem não encontrada", exception, request);
    }

    @ExceptionHandler(UnknownDestination.class)
    ProblemDetail unknownDestination(UnknownDestination exception, HttpServletRequest request) {
        return problem(HttpStatus.BAD_REQUEST, INVALID_REQUEST_TYPE, "Pedido inválido", exception, request);
    }

    private static ProblemDetail problem(HttpStatus status, String type, String title, RuntimeException exception,
                                         HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, exception.getMessage());
        problem.setType(URI.create(type));
        problem.setTitle(title);
        problem.setInstance(URI.create(request.getRequestURI()));
        return problem;
    }

    @Schema(description = "Pedido de devolução")
    public record ReturnRequest(@Schema(description = "Código do hub onde se devolve a bicicleta (máximo 64 caracteres)") @NotBlank @Size(max = MAX_DESTINATION_CODE_LENGTH) String hubCode) { }

    @Schema(description = "Pedido de desbloqueio")
    public record UnlockRequest(@Schema(description = "Identificador da reserva a desbloquear (campo `id` da reserva)") @NotNull UUID reservationId, @Schema(description = "Código do destino (hub ou ponto de interesse), opcional; ativa as regras de autonomia BR4 e BR5") @Size(max = MAX_DESTINATION_CODE_LENGTH) String destinationCode) { }

    @Schema(description = "Aviso de que a carga já não chega para voltar ao hub de origem (BR4)")
    public record ReturnWarningResponse(@Schema(description = "Instante em que o aviso foi emitido (UTC)") Instant issuedAt, @Schema(description = "Bateria, em %, no momento do aviso") int batteryPercentage) {
        static ReturnWarningResponse from(ReturnWarning warning) {
            return warning == null ? null : new ReturnWarningResponse(warning.issuedAt(), warning.batteryPercentage());
        }
    }

    @Schema(description = "Viagem do hóspede, a decorrer ou terminada")
    public record TripResponse(@Schema(description = "Identificador da viagem") UUID id, @Schema(description = "Reserva de origem") UUID reservationId, @Schema(description = "Identificador da bicicleta") UUID vehicleId, @Schema(description = "Código da bicicleta (B-NN)") String vehicleCode, @Schema(description = "Instante do desbloqueio (UTC)") Instant startedAt,
                               @Schema(description = "Hub de onde a bicicleta partiu") String originHubCode, @Schema(description = "Destino declarado no desbloqueio; `null` se foi uma viagem livre") String destinationCode, @Schema(description = "Bateria mínima, em %, para regressar ao hub de origem com a margem do contrato (BR4); `null` se o destino tem hub ou é livre") BigDecimal returnRequiredPercentage,
                               @Schema(description = "Aviso de carga emitido durante a viagem; `null` se ainda não houve") ReturnWarningResponse returnWarning, @Schema(description = "Devolução; `null` enquanto a viagem decorre") TripReturnResponse tripReturn,
                               @Schema(description = "IN_PROGRESS (a decorrer) ou FINISHED (devolvida)") TripHistoryEntry.Status status, @Schema(description = "Duração em segundos: até agora se a viagem decorre, total se terminou") long durationSeconds, @Schema(description = "Minutos cobrados: cada minuto iniciado conta (BR10); estimativa enquanto a viagem decorre") long chargedMinutes,
                               @Schema(description = "Preço de desbloqueio, em cêntimos") long unlockFeeCents, @Schema(description = "Preço do tempo, em cêntimos") long timeCents, @Schema(description = "Minutos de sobretaxa, além da duração máxima e da tolerância (BR11)") long surchargeMinutes, @Schema(description = "Sobretaxa, em cêntimos, com o limite do contrato (BR11)") long surchargeCents,
                               @Schema(description = "Encargo total, em cêntimos; estimativa enquanto a viagem decorre") long chargeCents, @Schema(description = "Parte do encargo ainda por cobrar, em cêntimos") long pendingCents) {
        static TripResponse from(TripService.TripHistoryItem item) {
            TripHistoryEntry entry = item.entry();
            Trip trip = entry.trip();
            TripCharge charge = entry.charge();
            TripReturnResponse tripReturn = entry.tripReturn() == null
                    ? null
                    : TripReturnResponse.from(entry.tripReturn(), item.settlement());
            return new TripResponse(trip.id(), trip.reservationId(), trip.vehicleId(), trip.vehicleCode(),
                    trip.startedAt(), trip.originHubCode(), trip.destinationCode(), trip.returnRequiredPercentage(),
                    ReturnWarningResponse.from(trip.returnWarning()), tripReturn, entry.status(),
                    entry.duration().toSeconds(), charge.chargedMinutes(), charge.unlockFeeCents(),
                    charge.timeCents(), charge.surchargeMinutes(), charge.surchargeCents(), charge.totalCents(),
                    entry.pendingCents());
        }
    }

    @Schema(description = "Devolução de uma viagem e o seu encargo")
    public record TripReturnResponse(@Schema(description = "Identificador da viagem") UUID tripId, @Schema(description = "Hub onde foi devolvida") String hubCode, @Schema(description = "Início da viagem (UTC)") Instant startedAt, @Schema(description = "Instante da devolução (UTC)") Instant endedAt, @Schema(description = "Duração da viagem em segundos") long durationSeconds,
                                     @Schema(description = "Versão do contrato com que o encargo foi calculado") int contractVersion, @Schema(description = "Minutos cobrados: cada minuto iniciado conta (BR10)") long chargedMinutes, @Schema(description = "Preço de desbloqueio, em cêntimos") long unlockFeeCents, @Schema(description = "Preço do tempo, em cêntimos") long timeCents,
                                     @Schema(description = "Minutos de sobretaxa, além da duração máxima e da tolerância (BR11)") long surchargeMinutes, @Schema(description = "Sobretaxa, em cêntimos, com o limite do contrato (BR11)") long surchargeCents, @Schema(description = "Encargo total, em cêntimos") long chargeCents,
                                     @Schema(description = "Liquidação da caução; `null` se ainda não existe") SettlementResponse settlement) {
        static TripReturnResponse from(TripReturn tripReturn, TripSettlement settlement) {
            TripCharge charge = tripReturn.charge();
            return new TripReturnResponse(tripReturn.tripId(), tripReturn.hubCode(), tripReturn.startedAt(),
                    tripReturn.endedAt(), tripReturn.duration().toSeconds(), tripReturn.contractVersion(),
                    charge.chargedMinutes(), charge.unlockFeeCents(), charge.timeCents(), charge.surchargeMinutes(),
                    charge.surchargeCents(), tripReturn.chargeCents(), SettlementResponse.from(settlement));
        }
    }

    @Schema(description = "Liquidação da caução de uma viagem (BR9)")
    public record SettlementResponse(@Schema(description = "Caução pré-autorizada, em cêntimos") long depositCents, @Schema(description = "Parte da caução capturada para pagar o encargo") long capturedCents, @Schema(description = "Parte da caução libertada ao cartão") long releasedCents, @Schema(description = "Diferença cobrada à parte quando o encargo passa a caução") long extraCents,
                                     @Schema(description = "SETTLING (a liquidar), CAPTURED, CHARGED, PENDING (cobrança à parte recusada) ou FAILED") TripSettlement.Status status, @Schema(description = "`true` se o serviço vai tentar cobrar de novo; o hóspede não tem de fazer nada") boolean retrying, @Schema(description = "Parte ainda por cobrar, em cêntimos") long pendingCents) {
        static SettlementResponse from(TripSettlement settlement) {
            return settlement == null ? null : new SettlementResponse(settlement.depositCents(),
                    settlement.capturedCents(), settlement.releasedCents(), settlement.extraCents(), settlement.status(),
                    settlement.retrying(), settlement.pendingCents());
        }
    }
}
