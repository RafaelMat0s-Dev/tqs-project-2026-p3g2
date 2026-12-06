package pt.marazul.metrics.infrastructure;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import pt.marazul.metrics.application.TechnicalMetricsService;

// desligável para os testes de aceitação, que escrevem na janela com um relógio deslocado
@ConditionalOnProperty(name = "marazul.metrics.sampling.enabled", havingValue = "true", matchIfMissing = true)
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
