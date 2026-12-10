package pt.marazul.trip.infrastructure;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import pt.marazul.telemetry.api.TelemetryReadingReceived;
import pt.marazul.trip.application.ReturnWarningService;

@Component
public class TelemetryReturnWarningListener {
    private static final Logger log = LoggerFactory.getLogger(TelemetryReturnWarningListener.class);

    private final ReturnWarningService warnings;

    public TelemetryReturnWarningListener(ReturnWarningService warnings) {
        this.warnings = warnings;
    }

    @EventListener
    public void on(TelemetryReadingReceived event) {
        try {
            warnings.onReading(event.vehicleCode(), event.batteryPercentage(), event.locked(), event.originAt());
        } catch (RuntimeException e) {
            log.atWarn()
                    .addKeyValue("vehicleCode", event.vehicleCode())
                    .setCause(e)
                    .log("Falha ao verificar o aviso de carga");
        }
    }
}
