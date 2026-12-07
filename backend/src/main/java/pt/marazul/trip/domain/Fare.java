package pt.marazul.trip.domain;

import pt.marazul.shared.domain.BusinessRuleViolation;

import java.time.Duration;

/**
 * Tarifário de uma viagem (BR10): preço de desbloqueio mais o preço de cada minuto iniciado.
 * Os valores vêm do contrato em vigor; o dinheiro é sempre em cêntimos.
 */
public record Fare(int unlockFeeCents, int perMinuteCents) {
    public static final String RULE = "BR10";

    private static final long SECONDS_PER_MINUTE = 60;

    public Fare {
        require(unlockFeeCents >= 0, "O preço de desbloqueio não pode ser negativo.");
        require(perMinuteCents >= 0, "O preço por minuto não pode ser negativo.");
    }

    public static long startedMinutes(Duration duration) {
        require(!duration.isNegative(), "A duração da viagem não pode ser negativa.");
        long seconds = duration.toSeconds() + (duration.toNanosPart() > 0 ? 1 : 0);
        return (seconds + SECONDS_PER_MINUTE - 1) / SECONDS_PER_MINUTE;
    }

    public long chargeCents(Duration duration) {
        return unlockFeeCents + perMinuteCents * startedMinutes(duration);
    }

    private static void require(boolean valid, String message) {
        if (!valid) {
            throw new BusinessRuleViolation(RULE, message);
        }
    }
}
