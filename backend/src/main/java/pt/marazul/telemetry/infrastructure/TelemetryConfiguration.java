package pt.marazul.telemetry.infrastructure;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import pt.marazul.telemetry.application.AlertRepository;
import pt.marazul.telemetry.application.AlertService;
import pt.marazul.telemetry.application.ShockEvents;
import pt.marazul.telemetry.application.TelemetryEvents;
import pt.marazul.telemetry.application.TelemetryIngestionService;
import pt.marazul.telemetry.application.TelemetryMetrics;
import pt.marazul.telemetry.application.TelemetrySource;
import pt.marazul.telemetry.application.VehicleTelemetryRepository;

import java.time.Clock;

@Configuration(proxyBeanMethods = false)
class TelemetryConfiguration {
    @Bean
    AlertService alertService(AlertRepository repository, ShockEvents events, Clock clock) {
        return new AlertService(repository, events, clock);
    }

    @Bean
    TelemetryIngestionService telemetryIngestionService(VehicleTelemetryRepository repository,
                                                        TelemetryMetrics metrics, TelemetryEvents events,
                                                        AlertService alerts, Clock clock, TelemetrySource source) {
        var service = new TelemetryIngestionService(repository, metrics, events, alerts, clock);
        source.subscribe(service);
        return service;
    }
}
