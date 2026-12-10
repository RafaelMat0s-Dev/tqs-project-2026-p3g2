package pt.marazul.trip.domain;

import pt.marazul.shared.domain.BusinessRuleViolation;

import java.time.Duration;

public record Fare(int unlockFeeCents, int perMinuteCents, Surcharge surcharge) {
    public static final String RULE = "BR10";
    private static final long SECONDS_PER_MINUTE = 60;

    public Fare {
        require(unlockFeeCents >= 0, "O preço de desbloqueio não pode ser negativo.");
        require(perMinuteCents >= 0, "O preço por minuto não pode ser negativo.");
        require(surcharge != null, "O tarifário tem de indicar a sobretaxa.");
    }

    public static long startedMinutes(Duration duration) {
        require(!duration.isNegative(), "A duração da viagem não pode ser negativa.");
        long seconds = duration.toSeconds() + (duration.toNanosPart() > 0 ? 1 : 0);
        return (seconds + SECONDS_PER_MINUTE - 1) / SECONDS_PER_MINUTE;
    }

    public TripCharge price(Duration duration) {
        long minutes = startedMinutes(duration);
        return new TripCharge(minutes, unlockFeeCents, Math.multiplyExact(perMinuteCents, minutes),
                surcharge.minutes(minutes), surcharge.cents(minutes));
    }

    public long chargeCents(Duration duration) {
        return price(duration).totalCents();
    }

    private static void require(boolean valid, String message) {
        if (!valid) {
            throw new BusinessRuleViolation(RULE, message);
        }
    }
}
