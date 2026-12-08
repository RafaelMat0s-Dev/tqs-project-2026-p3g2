package pt.marazul.metrics.api;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pt.marazul.metrics.application.TechnicalMetricsService;

@RestController
@RequestMapping("/api/metrics")
public class MetricsController {
    private final TechnicalMetricsService service;

    public MetricsController(TechnicalMetricsService service) {
        this.service = service;
    }

    @GetMapping("/technical")
    @PreAuthorize("hasAnyRole('ADMINISTRATOR','COORDINATOR','CLIENT_MANAGER')")
    public TechnicalMetricsView technical() {
        return TechnicalMetricsView.from(service.current());
    }
}
