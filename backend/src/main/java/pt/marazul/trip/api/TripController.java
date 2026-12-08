package pt.marazul.trip.api;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pt.marazul.trip.application.NotTheGuestsReservation;
import pt.marazul.trip.application.ReservationNotFound;
import pt.marazul.trip.application.TripNotFound;
import pt.marazul.trip.application.TripService;
import pt.marazul.trip.application.UnknownDestination;
import pt.marazul.trip.application.UnlockService;
import pt.marazul.trip.domain.ReturnWarning;
import pt.marazul.trip.domain.Trip;

import java.math.BigDecimal;
import java.net.URI;
import java.time.Instant;
import java.util.UUID;

@RestController
@RequestMapping("/api/trips")
public class TripController {
    private static final int MAX_DESTINATION_CODE_LENGTH = 64;
    private static final String ACCESS_DENIED_TYPE = "urn:marazul:erro:acesso-negado";
    private static final String NOT_FOUND_TYPE = "urn:marazul:erro:nao-encontrado";
    private static final String INVALID_REQUEST_TYPE = "urn:marazul:erro:pedido-invalido";

    private final UnlockService unlock;
    private final TripService trips;

    public TripController(UnlockService unlock, TripService trips) {
        this.unlock = unlock;
        this.trips = trips;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TripResponse unlock(@Valid @RequestBody UnlockRequest request, Authentication authentication) {
        return TripResponse.from(unlock.unlock(request.reservationId(), authentication.getName(), request.destinationCode()));
    }

    @GetMapping("/{id}")
    public TripResponse get(@PathVariable UUID id, Authentication authentication) {
        return TripResponse.from(trips.find(id, authentication.getName()));
    }

    @ExceptionHandler(NotTheGuestsReservation.class)
    ProblemDetail forbidden(NotTheGuestsReservation exception, HttpServletRequest request) {
        return problem(HttpStatus.FORBIDDEN, ACCESS_DENIED_TYPE, "Sem permissão", exception, request);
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

    public record UnlockRequest(@NotNull UUID reservationId, @Size(max = MAX_DESTINATION_CODE_LENGTH) String destinationCode) { }

    public record ReturnWarningResponse(Instant issuedAt, int batteryPercentage) {
        static ReturnWarningResponse from(ReturnWarning warning) {
            return warning == null ? null : new ReturnWarningResponse(warning.issuedAt(), warning.batteryPercentage());
        }
    }

    public record TripResponse(UUID id, UUID reservationId, UUID vehicleId, String vehicleCode, Instant startedAt,
                               String originHubCode, String destinationCode, BigDecimal returnRequiredPercentage,
                               ReturnWarningResponse returnWarning) {
        static TripResponse from(Trip trip) {
            return new TripResponse(trip.id(), trip.reservationId(), trip.vehicleId(), trip.vehicleCode(), trip.startedAt(),
                    trip.originHubCode(), trip.destinationCode(), trip.returnRequiredPercentage(),
                    ReturnWarningResponse.from(trip.returnWarning()));
        }
    }
}
