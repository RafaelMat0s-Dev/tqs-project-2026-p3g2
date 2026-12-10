package pt.marazul.trip.infrastructure;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.stereotype.Component;
import pt.marazul.trip.application.ReturnWarningMetrics;

import java.time.Duration;

@Component
class MicrometerReturnWarningMetrics implements ReturnWarningMetrics {
    private static final Duration SLO = Duration.ofSeconds(5);

    private final Counter warnings;
    private final Timer latency;

    MicrometerReturnWarningMetrics(MeterRegistry registry) {
        this.warnings = Counter.builder("marazul.trips.return.warnings").register(registry);
        this.latency = Timer.builder("marazul.trips.return.warning.latency")
                .publishPercentileHistogram()
                .serviceLevelObjectives(SLO)
                .register(registry);
    }

    @Override
    public void warningIssued(Duration latency) {
        warnings.increment();
        this.latency.record(latency);
    }
}
