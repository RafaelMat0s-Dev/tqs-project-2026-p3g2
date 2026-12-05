package pt.marazul.booking.domain;

import java.time.Duration;
import java.time.Instant;

public record ReservationPeriod(Instant startsAt, Instant endsAt) {
    public static ReservationPeriod starting(Instant start, Duration maximumDuration) {
        if (maximumDuration.isZero() || maximumDuration.isNegative()) {
            throw new IllegalArgumentException("A duração máxima da reserva tem de ser positiva.");
        }
        return new ReservationPeriod(start, start.plus(maximumDuration));
    }

    public boolean overlaps(ReservationPeriod other) {
        return startsAt.isBefore(other.endsAt) && other.startsAt.isBefore(endsAt);
    }

    public boolean hasStartedAt(Instant now) {
        return !now.isBefore(startsAt);
    }
}
