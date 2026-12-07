package pt.marazul.trip.domain;

import pt.marazul.shared.domain.BusinessRuleViolation;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * Devolução de uma viagem num hub: hora de fim e encargo calculado com o tarifário do contrato (BR10).
 * Fica separada da {@code Trip} para a viagem e a devolução evoluírem sem conflitos.
 */
public record TripReturn(UUID tripId, String hubCode, Instant startedAt, Instant endedAt, long chargeCents) {
    public static final String RULE = "TRIP";

    public static TripReturn of(UUID tripId, Instant startedAt, String hubCode, Instant endedAt, Fare fare) {
        require(hubCode != null && !hubCode.isBlank(), "A bicicleta tem de ser devolvida num hub.");
        require(!endedAt.isBefore(startedAt), "A viagem não pode terminar antes de começar.");
        return new TripReturn(tripId, hubCode, startedAt, endedAt, fare.chargeCents(Duration.between(startedAt, endedAt)));
    }

    public Duration duration() {
        return Duration.between(startedAt, endedAt);
    }

    private static void require(boolean valid, String message) {
        if (!valid) {
            throw new BusinessRuleViolation(RULE, message);
        }
    }
}
