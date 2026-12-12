package pt.marazul.trip.application;

import org.springframework.stereotype.Service;
import pt.marazul.trip.domain.Trip;
import pt.marazul.trip.domain.TripReturn;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** US-E8-03: o que o coordenador de operações vê e faz sobre as viagens em curso. */
@Service
public class TripOperationsService {
    private final InProgressTripsPort inProgress;
    private final ReturnService returns;
    private final Clock clock;

    public TripOperationsService(InProgressTripsPort inProgress, ReturnService returns, Clock clock) {
        this.inProgress = inProgress;
        this.returns = returns;
        this.clock = clock;
    }

    public List<TripInProgress> inProgress() {
        Instant now = clock.instant();
        return inProgress.findInProgress().stream()
                .map(trip -> new TripInProgress(trip, Duration.between(trip.startedAt(), now)))
                .toList();
    }

    public TripReturn forceClose(UUID tripId) {
        return returns.forceClose(tripId);
    }

    public record TripInProgress(Trip trip, Duration elapsed) { }
}
