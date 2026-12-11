package pt.marazul.trip.api;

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

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TripResponse unlock(@Valid @RequestBody UnlockRequest request, Authentication authentication) {
        Trip trip = unlock.unlock(request.reservationId(), authentication.getName(), request.destinationCode());
        return TripResponse.from(trips.describe(trip));
    }

    @GetMapping
    public List<TripResponse> list(@RequestParam(name = "mine", required = false) String mine,
                                   @RequestParam(name = "guestId", required = false) String guestId,
                                   Authentication authentication) {
        boolean ownHistory = mine == null || mine.isBlank() || "true".equalsIgnoreCase(mine);
        return trips.listForGuest(authentication.getName(), guestId, ownHistory).stream()
                .map(TripResponse::from)
                .toList();
    }

    @GetMapping("/{id}")
    public TripResponse get(@PathVariable UUID id, Authentication authentication) {
        Trip trip = trips.find(id, authentication.getName());
        return TripResponse.from(trips.describe(trip));
    }

    @PostMapping("/{id}/return")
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

    public record ReturnRequest(@NotBlank @Size(max = MAX_DESTINATION_CODE_LENGTH) String hubCode) { }

    public record UnlockRequest(@NotNull UUID reservationId, @Size(max = MAX_DESTINATION_CODE_LENGTH) String destinationCode) { }

    public record ReturnWarningResponse(Instant issuedAt, int batteryPercentage) {
        static ReturnWarningResponse from(ReturnWarning warning) {
            return warning == null ? null : new ReturnWarningResponse(warning.issuedAt(), warning.batteryPercentage());
        }
    }

    public record TripResponse(UUID id, UUID reservationId, UUID vehicleId, String vehicleCode, Instant startedAt,
                               String originHubCode, String destinationCode, BigDecimal returnRequiredPercentage,
                               ReturnWarningResponse returnWarning, TripReturnResponse tripReturn,
                               TripHistoryEntry.Status status, long durationSeconds, long chargedMinutes,
                               long unlockFeeCents, long timeCents, long surchargeMinutes, long surchargeCents,
                               long chargeCents, long pendingCents) {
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

    public record TripReturnResponse(UUID tripId, String hubCode, Instant startedAt, Instant endedAt, long durationSeconds,
                                     int contractVersion, long chargedMinutes, long unlockFeeCents, long timeCents,
                                     long surchargeMinutes, long surchargeCents, long chargeCents,
                                     SettlementResponse settlement) {
        static TripReturnResponse from(TripReturn tripReturn, TripSettlement settlement) {
            TripCharge charge = tripReturn.charge();
            return new TripReturnResponse(tripReturn.tripId(), tripReturn.hubCode(), tripReturn.startedAt(),
                    tripReturn.endedAt(), tripReturn.duration().toSeconds(), tripReturn.contractVersion(),
                    charge.chargedMinutes(), charge.unlockFeeCents(), charge.timeCents(), charge.surchargeMinutes(),
                    charge.surchargeCents(), tripReturn.chargeCents(), SettlementResponse.from(settlement));
        }
    }

    public record SettlementResponse(long depositCents, long capturedCents, long releasedCents, long extraCents,
                                     TripSettlement.Status status, boolean retrying, long pendingCents) {
        static SettlementResponse from(TripSettlement settlement) {
            return settlement == null ? null : new SettlementResponse(settlement.depositCents(),
                    settlement.capturedCents(), settlement.releasedCents(), settlement.extraCents(), settlement.status(),
                    settlement.retrying(), settlement.pendingCents());
        }
    }
}
