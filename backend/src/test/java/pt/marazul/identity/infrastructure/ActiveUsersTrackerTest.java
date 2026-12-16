package pt.marazul.identity.infrastructure;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import pt.marazul.cucumber.MutableClock;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static pt.marazul.identity.infrastructure.ActiveUsersTracker.Kind.GUEST;
import static pt.marazul.identity.infrastructure.ActiveUsersTracker.Kind.STAFF;

class ActiveUsersTrackerTest {
    private static final Instant START = Instant.parse("2026-07-14T09:00:00Z");

    private final MutableClock clock = new MutableClock(START, ZoneOffset.UTC);
    private final ActiveUsersTracker tracker = new ActiveUsersTracker(clock, Duration.ofMinutes(5));

    @Test
    void countsDistinctUsersPerKind() {
        tracker.seen(GUEST, "marta");
        tracker.seen(GUEST, "marta");
        tracker.seen(GUEST, "joao");
        tracker.seen(STAFF, "helena@marazul.test");

        assertThat(tracker.active(GUEST)).isEqualTo(2);
        assertThat(tracker.active(STAFF)).isEqualTo(1);
    }

    @ParameterizedTest
    @CsvSource({"299, 1", "300, 1", "301, 0"})
    void forgetsUsersSeenBeforeTheWindow(long secondsLater, long expected) {
        tracker.seen(GUEST, "marta");

        clock.set(START.plusSeconds(secondsLater));

        assertThat(tracker.active(GUEST)).isEqualTo(expected);
    }

    @Test
    void aNewRequestRestartsTheWindow() {
        tracker.seen(GUEST, "marta");
        clock.set(START.plusSeconds(240));
        tracker.seen(GUEST, "marta");

        clock.set(START.plusSeconds(480));

        assertThat(tracker.active(GUEST)).isEqualTo(1);
    }

    @Test
    void publishesOneGaugePerKind() {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        tracker.bindTo(registry);
        tracker.seen(STAFF, "helena@marazul.test");

        assertThat(registry.get("marazul.users.active").tag("kind", "staff").gauge().value()).isEqualTo(1.0);
        assertThat(registry.get("marazul.users.active").tag("kind", "guest").gauge().value()).isZero();
    }
}
