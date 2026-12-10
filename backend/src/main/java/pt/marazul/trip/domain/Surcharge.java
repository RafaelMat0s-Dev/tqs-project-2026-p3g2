package pt.marazul.trip.domain;

import pt.marazul.shared.domain.BusinessRuleViolation;

public record Surcharge(int maxDurationMinutes, int toleranceMinutes, int perMinuteCents, int capCents) {
    public static final String RULE = "BR11";

    public Surcharge {
        require(maxDurationMinutes >= 0, "A duração máxima não pode ser negativa.");
        require(toleranceMinutes >= 0, "A tolerância da sobretaxa não pode ser negativa.");
        require(perMinuteCents >= 0, "A sobretaxa por minuto não pode ser negativa.");
        require(capCents >= 0, "O limite da sobretaxa não pode ser negativo.");
    }

    public long minutes(long startedMinutes) {
        require(startedMinutes >= 0, "Os minutos da viagem não podem ser negativos.");
        return Math.max(0, startedMinutes - maxDurationMinutes - toleranceMinutes);
    }

    public long cents(long startedMinutes) {
        long minutes = minutes(startedMinutes);
        if (perMinuteCents == 0) {
            return 0;
        }
        return minutes > capCents / perMinuteCents ? capCents : minutes * perMinuteCents;
    }

    private static void require(boolean valid, String message) {
        if (!valid) {
            throw new BusinessRuleViolation(RULE, message);
        }
    }
}
