package pt.marazul.fleet.infrastructure;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.MeterBinder;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.springframework.stereotype.Component;
import pt.marazul.fleet.application.FleetService;
import pt.marazul.fleet.application.FleetSnapshot;
import pt.marazul.fleet.domain.VehicleStatus;

@Component
class FleetMetrics implements MeterBinder {
    static final Duration REFRESH_INTERVAL = Duration.ofSeconds(5);

    private final FleetService fleet;
    private final Clock clock;
    private FleetSnapshot snapshot;
    private Instant refreshedAt;

    FleetMetrics(FleetService fleet, Clock clock) {
        this.fleet = fleet;
        this.clock = clock;
    }

    @Override
    public void bindTo(MeterRegistry registry) {
        for (VehicleStatus status : VehicleStatus.values()) {
            Gauge.builder("marazul.fleet.vehicles", () -> current().count(status))
                    .tag("status", status.name())
                    .description("Veículos por estado")
                    .register(registry);
        }
        Gauge.builder("marazul.fleet.vehicles.low.battery", () -> current().lowBattery())
                .description("Veículos com bateria abaixo do mínimo do contrato (BR1)")
                .register(registry);
    }

    private synchronized FleetSnapshot current() {
        Instant now = clock.instant();
        if (snapshot == null || !now.isBefore(refreshedAt.plus(REFRESH_INTERVAL))) {
            snapshot = fleet.snapshot();
            refreshedAt = now;
        }
        return snapshot;
    }
}
