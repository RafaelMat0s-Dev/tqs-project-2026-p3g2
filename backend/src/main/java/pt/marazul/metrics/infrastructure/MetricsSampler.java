package pt.marazul.metrics.infrastructure;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import pt.marazul.metrics.application.TechnicalMetricsService;

@Component
public class MetricsSampler {
    private final TechnicalMetricsService service;

    public MetricsSampler(TechnicalMetricsService service) {
        this.service = service;
    }

    @Scheduled(fixedRate = 60_000)
    public void sample() {
        service.sample();
    }
}
