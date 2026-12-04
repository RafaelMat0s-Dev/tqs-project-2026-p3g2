package pt.marazul.fleet.infrastructure;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.MeterBinder;
import org.springframework.stereotype.Component;
import pt.marazul.fleet.application.FleetService;
import pt.marazul.fleet.domain.VehicleStatus;

@Component
class FleetMetrics implements MeterBinder {
    private final FleetService fleet;

    FleetMetrics(FleetService fleet) {
        this.fleet = fleet;
    }

    @Override
    public void bindTo(MeterRegistry registry) {
        for (VehicleStatus status : VehicleStatus.values()) {
            Gauge.builder("marazul.fleet.vehicles", () -> fleet.countByStatus(status))
                    .tag("status", status.name())
                    .description("Veículos por estado")
                    .register(registry);
        }
        Gauge.builder("marazul.fleet.vehicles.low.battery", fleet::countLowBattery)
                .description("Veículos com bateria abaixo do mínimo do contrato (BR1)")
                .register(registry);
    }
}
