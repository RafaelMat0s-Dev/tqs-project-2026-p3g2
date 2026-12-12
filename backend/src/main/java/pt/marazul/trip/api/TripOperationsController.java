package pt.marazul.trip.api;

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
public class TripOperationsController {
    private static final String COORDINATOR_ONLY = "hasRole('COORDINATOR')";

    private final TripOperationsService operations;
    private final TripService trips;

    public TripOperationsController(TripOperationsService operations, TripService trips) {
        this.operations = operations;
        this.trips = trips;
    }

    @GetMapping("/in-progress")
    @PreAuthorize(COORDINATOR_ONLY)
    public List<TripInProgressResponse> inProgress() {
        return operations.inProgress().stream().map(TripInProgressResponse::from).toList();
    }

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
