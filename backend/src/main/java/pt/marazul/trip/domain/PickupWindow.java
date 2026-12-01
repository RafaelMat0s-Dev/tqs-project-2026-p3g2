package pt.marazul.trip.domain;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

public record PickupWindow(Instant reservationStart, Duration length) {
    private static final DateTimeFormatter OPENING = DateTimeFormatter.ofPattern("dd/MM 'às' HH:mm");

    public Instant opensAt() {
        return reservationStart;
    }

    public Instant closesAt() {
        return reservationStart.plus(length);
    }

    public boolean isNotYetOpenAt(Instant instant) {
        return instant.isBefore(opensAt());
    }

    public boolean allowsUnlockAt(Instant instant) {
        return !isNotYetOpenAt(instant) && !instant.isAfter(closesAt());
    }

    public TripRuleViolation notYetOpen(ZoneId zone) {
        return new TripRuleViolation("BR6",
                "A janela de levantamento abre a " + OPENING.format(opensAt().atZone(zone))
                        + ". Tente novamente a essa hora.");
    }

    public TripRuleViolation closed() {
        return new TripRuleViolation("BR6",
                "A sua reserva expirou porque passaram mais de " + length.toMinutes()
                        + " minutos. Faça uma nova reserva.");
    }
}
