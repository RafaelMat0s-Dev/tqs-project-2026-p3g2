package pt.marazul.maintenance.domain;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

public final class OperatingHoursDeadline {

    public static final LocalTime OPENS = LocalTime.of(8, 0);
    public static final LocalTime CLOSES = LocalTime.of(20, 0);

    private OperatingHoursDeadline() {
    }

    public static Instant add(Instant start, int hours, ZoneId zone) {
        ZonedDateTime cursor = start.atZone(zone);
        Duration remaining = Duration.ofHours(hours);
        while (true) {
            if (cursor.toLocalTime().isBefore(OPENS)) {
                cursor = cursor.with(OPENS);
            } else if (!cursor.toLocalTime().isBefore(CLOSES)) {
                cursor = nextOpening(cursor, zone);
            }
            ZonedDateTime closing = cursor.with(CLOSES);
            Duration left = Duration.between(cursor, closing);
            if (remaining.compareTo(left) <= 0) {
                return cursor.plus(remaining).toInstant();
            }
            remaining = remaining.minus(left);
            cursor = nextOpening(cursor, zone);
        }
    }

    private static ZonedDateTime nextOpening(ZonedDateTime cursor, ZoneId zone) {
        return cursor.toLocalDate().plusDays(1).atTime(OPENS).atZone(zone);
    }
}
