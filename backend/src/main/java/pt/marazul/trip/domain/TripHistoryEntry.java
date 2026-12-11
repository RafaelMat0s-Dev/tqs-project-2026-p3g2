package pt.marazul.trip.domain;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

public record TripHistoryEntry(
        Trip trip,
        Status status,
        Duration duration,
        TripCharge charge,
        TripReturn tripReturn,
        long pendingCents) {

    public enum Status {
        IN_PROGRESS,
        FINISHED
    }

    public TripHistoryEntry {
        Objects.requireNonNull(trip, "A entrada do histórico tem de indicar a viagem.");
        Objects.requireNonNull(status, "A entrada do histórico tem de indicar o estado.");
        Objects.requireNonNull(duration, "A entrada do histórico tem de indicar a duração.");
        Objects.requireNonNull(charge, "A entrada do histórico tem de indicar o encargo.");
        if (duration.isNegative()) {
            throw new IllegalArgumentException("A duração da viagem não pode ser negativa.");
        }
        if (pendingCents < 0) {
            throw new IllegalArgumentException("O valor pendente não pode ser negativo.");
        }
        if (status == Status.FINISHED && tripReturn == null) {
            throw new IllegalArgumentException("Uma viagem terminada tem de indicar a devolução.");
        }
        if (status == Status.IN_PROGRESS && tripReturn != null) {
            throw new IllegalArgumentException("Uma viagem em curso não tem devolução.");
        }
        if (tripReturn != null && !tripReturn.tripId().equals(trip.id())) {
            throw new IllegalArgumentException("A devolução não pertence a esta viagem.");
        }
    }

    public static TripHistoryEntry ofFinished(Trip trip, TripReturn tripReturn, long pendingCents) {
        Objects.requireNonNull(trip, "A viagem é obrigatória.");
        Objects.requireNonNull(tripReturn, "A devolução é obrigatória.");
        return new TripHistoryEntry(trip, Status.FINISHED, tripReturn.duration(), tripReturn.charge(), tripReturn,
                pendingCents);
    }

    public static TripHistoryEntry ofOngoing(Trip trip, Instant now, Fare fare) {
        Objects.requireNonNull(trip, "A viagem é obrigatória.");
        Objects.requireNonNull(now, "O instante atual é obrigatório.");
        Objects.requireNonNull(fare, "O tarifário é obrigatório.");
        Duration elapsed = Duration.between(trip.startedAt().truncatedTo(ChronoUnit.SECONDS),
                now.truncatedTo(ChronoUnit.SECONDS));
        Duration duration = elapsed.isNegative() ? Duration.ZERO : elapsed;
        return new TripHistoryEntry(trip, Status.IN_PROGRESS, duration, fare.price(duration), null, 0);
    }

    public boolean hasPendingCharge() {
        return pendingCents > 0;
    }
}
