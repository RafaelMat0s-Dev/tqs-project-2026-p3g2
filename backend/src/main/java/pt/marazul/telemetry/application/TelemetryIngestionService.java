package pt.marazul.telemetry.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import pt.marazul.telemetry.domain.TelemetryReading;

import java.time.Clock;
import java.time.Duration;
import java.util.Optional;

public class TelemetryIngestionService implements TelemetryListener {
    private static final Logger LOG = LoggerFactory.getLogger(TelemetryIngestionService.class);
    private final VehicleTelemetryRepository repository;
    private final TelemetryMetrics metrics;
    private final TelemetryEvents events;
    private final AlertService alerts;
    private final Clock clock;
    private static final Duration MAX_FUTURE_SKEW = Duration.ofSeconds(60);

    public TelemetryIngestionService(VehicleTelemetryRepository repository, TelemetryMetrics metrics,
                                     TelemetryEvents events, AlertService alerts, Clock clock) {
        this.repository = repository;
        this.metrics = metrics;
        this.events = events;
        this.alerts = alerts;
        this.clock = clock;
    }

    @Override
    public void onReading(TelemetryReading reading) {
        if (reading.originAt().isAfter(clock.instant().plus(MAX_FUTURE_SKEW))) {
            metrics.readingRejected();
            return;
        }
        if (repository.saveIfNewer(reading)) {
            var delay = Duration.between(reading.originAt(), clock.instant());
            metrics.readingApplied(delay.isNegative() ? Duration.ZERO : delay);
            if (reading.shock()) {
                try {
                    alerts.onShock(reading);
                } catch (RuntimeException e) {
                    LOG.error("Falha ao abrir o alerta de choque da bicicleta {}", reading.vehicleCode(), e);
                }
            }
            events.readingApplied(reading);
        } else {
            metrics.readingDiscarded();
        }
    }

    @Override
    public void onInvalidMessage(String reason) {
        metrics.readingRejected();
    }

    public Optional<TelemetryReading> latest(String vehicleCode) {
        return repository.findLatest(vehicleCode);
    }
}
