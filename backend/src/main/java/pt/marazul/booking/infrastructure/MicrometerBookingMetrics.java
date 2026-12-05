package pt.marazul.booking.infrastructure;

import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;
import pt.marazul.booking.application.BookingMetrics;

import java.util.Locale;

@Component
class MicrometerBookingMetrics implements BookingMetrics {
    private static final String BOOKINGS = "marazul.bookings";
    private static final String ACTIVATIONS = "marazul.bookings.activations";
    private static final String NO_RULE = "none";

    private final MeterRegistry registry;

    MicrometerBookingMetrics(MeterRegistry registry) {
        this.registry = registry;
    }

    @Override
    public void accepted(Kind kind) {
        booking("accepted", NO_RULE, kind);
    }

    @Override
    public void rejected(Kind kind, String rule) {
        booking("rejected", rule, kind);
    }

    @Override
    public void cancelled() {
        booking("cancelled", NO_RULE, Kind.SCHEDULED);
    }

    @Override
    public void activated() {
        registry.counter(ACTIVATIONS, "result", "reserved").increment();
    }

    @Override
    public void activationSkipped() {
        registry.counter(ACTIVATIONS, "result", "vehicle_unavailable").increment();
    }

    private void booking(String result, String rule, Kind kind) {
        registry.counter(BOOKINGS, "result", result, "rule", rule, "kind", kind.name().toLowerCase(Locale.ROOT)).increment();
    }
}
