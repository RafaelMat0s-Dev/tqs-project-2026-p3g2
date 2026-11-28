package pt.marazul.identity.domain;

import java.time.Duration;
import java.time.Instant;

public record GuestAccessWindow(Instant checkIn, Instant checkOut, Duration grace) {

    public Instant closesAt() {
        return checkOut.plus(grace);
    }

    public boolean allowsLoginAt(Instant at) {
        return !at.isBefore(checkIn) && !at.isAfter(closesAt());
    }

    public Instant sessionExpiry(Instant loginAt, Duration maxSession) {
        Instant byDuration = loginAt.plus(maxSession);
        return byDuration.isBefore(closesAt()) ? byDuration : closesAt();
    }

    public IdentityRuleViolation closed() {
        return new IdentityRuleViolation("BR13",
                "Este código não é válido neste momento. Vale do check-in até " + describeGrace()
                        + " depois do check-out.");
    }

    private String describeGrace() {
        if (grace.toMinutes() % 60 == 0) {
            long hours = grace.toHours();
            return hours + (hours == 1 ? " hora" : " horas");
        }
        long minutes = grace.toMinutes();
        return minutes + (minutes == 1 ? " minuto" : " minutos");
    }
}
