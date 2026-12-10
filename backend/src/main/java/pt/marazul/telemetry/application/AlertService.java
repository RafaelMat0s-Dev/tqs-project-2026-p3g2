package pt.marazul.telemetry.application;

import pt.marazul.shared.domain.BusinessRuleConflict;
import pt.marazul.telemetry.domain.Alert;
import pt.marazul.telemetry.domain.TelemetryReading;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

public class AlertService {
    private final AlertRepository repository;
    private final ShockEvents events;
    private final Clock clock;

    public AlertService(AlertRepository repository, ShockEvents events, Clock clock) {
        this.repository = repository;
        this.events = events;
        this.clock = clock;
    }

    public void onShock(TelemetryReading reading) {
        var alert = Alert.open(UUID.randomUUID(), reading.vehicleCode(), reading.hubId(), clock.instant());
        repository.openIfNone(alert).ifPresent(events::shockDetected);
    }

    public List<Alert> open() {
        return repository.findOpen();
    }

    public Alert acknowledge(UUID id, String by) {
        var alert = repository.findById(id).orElseThrow(() -> new AlertNotFound("Alerta não encontrado."));
        var acknowledged = alert.acknowledge(by, clock.instant());
        if (!repository.acknowledge(id, by, acknowledged.acknowledgedAt())) {
            throw new BusinessRuleConflict(Alert.ACKNOWLEDGED_RULE, Alert.ACKNOWLEDGED_MESSAGE);
        }
        return acknowledged;
    }
}
