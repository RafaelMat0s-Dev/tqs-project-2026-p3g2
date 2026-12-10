package pt.marazul.telemetry.infrastructure;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import pt.marazul.telemetry.api.ShockDetected;
import pt.marazul.telemetry.application.ShockEvents;
import pt.marazul.telemetry.domain.Alert;

@Component
class SpringShockEvents implements ShockEvents {
    private final ApplicationEventPublisher publisher;

    SpringShockEvents(ApplicationEventPublisher publisher) {
        this.publisher = publisher;
    }

    @Override
    public void shockDetected(Alert alert) {
        publisher.publishEvent(new ShockDetected(alert.id(), alert.vehicleCode(), alert.hubId(), alert.detectedAt()));
    }
}
