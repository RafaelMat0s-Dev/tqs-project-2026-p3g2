package pt.marazul.metrics.api;

import io.swagger.v3.oas.annotations.Operation;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pt.marazul.metrics.application.BusinessMetricsService;
import pt.marazul.metrics.application.TechnicalMetricsService;
import pt.marazul.metrics.domain.ReportingPeriod;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/metrics")
public class MetricsController {
    private final TechnicalMetricsService service;
    private final BusinessMetricsService business;

    public MetricsController(TechnicalMetricsService service, BusinessMetricsService business) {
        this.service = service;
        this.business = business;
    }

    @Operation(summary = "Indicadores técnicos")
    @GetMapping("/technical")
    @PreAuthorize("hasAnyRole('ADMINISTRATOR','COORDINATOR','CLIENT_MANAGER')")
    public TechnicalMetricsView technical() {
        return TechnicalMetricsView.from(service.current());
    }

    @Operation(summary = "Indicadores de negócio de um período (só agregados)")
    @GetMapping("/business")
    @PreAuthorize("hasAnyRole('ADMINISTRATOR','COORDINATOR','CLIENT_MANAGER')")
    public BusinessMetricsView business(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return BusinessMetricsView.from(business.report(new ReportingPeriod(from, to)));
    }
}
