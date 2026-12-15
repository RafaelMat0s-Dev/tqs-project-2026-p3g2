package pt.marazul.trip.domain;

import pt.marazul.shared.domain.BusinessRuleViolation;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

public record TripReturn(UUID tripId, String hubCode, Instant startedAt, Instant endedAt, int contractVersion,
                         TripCharge charge) {
    public static final String RULE = "TRIP";

    public static TripReturn of(UUID tripId, Instant startedAt, String hubCode, Instant endedAt, int contractVersion,
                                Fare fare) {
        require(hubCode != null && !hubCode.isBlank(), "A bicicleta tem de ser devolvida num hub.");
        return ending(tripId, startedAt, hubCode, endedAt, contractVersion, fare);
    }

    public static TripReturn forcedClose(UUID tripId, Instant startedAt, Instant closedAt, int contractVersion,
                                         Fare fare) {
        return ending(tripId, startedAt, null, closedAt, contractVersion, fare);
    }

    private static TripReturn ending(UUID tripId, Instant startedAt, String hubCode, Instant endedAt,
                                     int contractVersion, Fare fare) {
        require(!endedAt.isBefore(startedAt), "A viagem não pode terminar antes de começar.");
        return new TripReturn(tripId, hubCode, startedAt, endedAt, contractVersion,
                fare.price(wholeSeconds(startedAt, endedAt)));
    }

    public boolean forced() {
        return hubCode == null;
    }

    public Duration duration() {
        return wholeSeconds(startedAt, endedAt);
    }

    private static Duration wholeSeconds(Instant startedAt, Instant endedAt) {
        return Duration.between(startedAt.truncatedTo(ChronoUnit.SECONDS), endedAt.truncatedTo(ChronoUnit.SECONDS));
    }

    public long chargeCents() {
        return charge.totalCents();
    }

    private static void require(boolean valid, String message) {
        if (!valid) {
            throw new BusinessRuleViolation(RULE, message);
        }
    }
}
