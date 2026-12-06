package pt.marazul.metrics.infrastructure;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import pt.marazul.metrics.application.TechnicalMetricsService;

@Component
public class MetricsSampler {
    public MetricsSampler(TechnicalMetricsService service) {
    }

    @Scheduled(fixedRate = 60_000)
    public void sample() {
        throw new UnsupportedOperationException();
    }
}
