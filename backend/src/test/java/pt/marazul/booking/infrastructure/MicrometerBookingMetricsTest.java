package pt.marazul.booking.infrastructure;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import pt.marazul.booking.application.BookingMetrics.Kind;

import static org.assertj.core.api.Assertions.assertThat;

class MicrometerBookingMetricsTest {
    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    private final MicrometerBookingMetrics metrics = new MicrometerBookingMetrics(registry);

    private double count(String name, String... tags) {
        return registry.get(name).tags(tags).counter().count();
    }

    @Test
    void acceptedReservationsAreCountedByKind() {
        metrics.accepted(Kind.IMMEDIATE);
        metrics.accepted(Kind.SCHEDULED);
        metrics.accepted(Kind.SCHEDULED);

        assertThat(count("marazul.bookings", "result", "accepted", "rule", "none", "kind", "immediate")).isEqualTo(1);
        assertThat(count("marazul.bookings", "result", "accepted", "rule", "none", "kind", "scheduled")).isEqualTo(2);
    }

    @Test
    void rejectedReservationsAreCountedByRuleAndKind() {
        metrics.rejected(Kind.SCHEDULED, "BR7");
        metrics.rejected(Kind.SCHEDULED, "RESERVATION_LIFECYCLE");

        assertThat(count("marazul.bookings", "result", "rejected", "rule", "BR7", "kind", "scheduled")).isEqualTo(1);
        assertThat(count("marazul.bookings", "result", "rejected", "rule", "RESERVATION_LIFECYCLE", "kind", "scheduled")).isEqualTo(1);
    }

    @Test
    void cancellationsAreCountedAsScheduled() {
        metrics.cancelled();

        assertThat(count("marazul.bookings", "result", "cancelled", "rule", "none", "kind", "scheduled")).isEqualTo(1);
    }

    @Test
    void activationsAreCountedByOutcome() {
        metrics.activated();
        metrics.activationSkipped();
        metrics.activationSkipped();

        assertThat(count("marazul.bookings.activations", "result", "reserved")).isEqualTo(1);
        assertThat(count("marazul.bookings.activations", "result", "vehicle_unavailable")).isEqualTo(2);
    }
}
