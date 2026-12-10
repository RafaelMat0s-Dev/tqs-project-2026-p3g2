package pt.marazul.autonomy.domain;

import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;

import pt.marazul.shared.domain.BusinessRuleViolation;

/** BR5: for a point of interest, the unlock is refused if the expected return passes the return deadline. */
public final class ReturnDeadline {
    private static final String RULE = "BR5";
    private static final DateTimeFormatter HOURS = DateTimeFormatter.ofPattern("HH:mm");
    private static final long METERS_PER_KM = 1000;
    private static final long MINUTES_PER_HOUR = 60;

    private ReturnDeadline() {
    }

    public static int roundTripMinutes(int outboundMeters, int returnMeters, int speedKmh) {
        if (outboundMeters < 0 || returnMeters < 0) {
            throw new IllegalArgumentException("distances must not be negative");
        }
        if (speedKmh <= 0) {
            throw new IllegalArgumentException("speed must be positive: " + speedKmh);
        }
        long meters = (long) outboundMeters + returnMeters;
        return Math.toIntExact(Math.ceilDiv(meters * MINUTES_PER_HOUR, speedKmh * METERS_PER_KM));
    }

    public static void checkUnlock(Instant unlockAt, int roundTripMinutes, LocalTime deadline, ZoneId zone) {
        ZonedDateTime expectedReturn = unlockAt.plusSeconds(roundTripMinutes * MINUTES_PER_HOUR).atZone(zone);
        ZonedDateTime limit = unlockAt.atZone(zone).with(deadline);
        if (expectedReturn.isAfter(limit)) {
            throw new BusinessRuleViolation(RULE, "O regresso previsto às " + HOURS.format(expectedReturn)
                    + " passa a hora-limite das " + HOURS.format(deadline) + ".");
        }
    }
}
