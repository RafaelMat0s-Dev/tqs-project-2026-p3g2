package pt.marazul.metrics.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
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
@Tag(name = "Indicadores", description = "Indicadores técnicos (SLO) e de negócio. Só a equipa, e os de negócio são apenas agregados: sem hóspedes nem trajetos.")
@SecurityRequirement(name = "staffSession")
public class MetricsController {
    private final TechnicalMetricsService service;
    private final BusinessMetricsService business;

    public MetricsController(TechnicalMetricsService service, BusinessMetricsService business) {
        this.service = service;
        this.business = business;
    }

    @GetMapping("/technical")
    @Operation(summary = "Indicadores técnicos",
            description = "Resumo do serviço em execução: pedidos, latência p95, percentagem de erros 5xx e atraso p95 da telemetria. As duas marcas `…AboveLimit` dizem se o valor ultrapassa o limite do SLO. Os valores a `null` significam que ainda não há amostra suficiente. Os mesmos dados, em bruto, estão em /actuator/prometheus.")
    @ApiResponse(responseCode = "200", description = "Indicadores técnicos")
    @ApiResponse(responseCode = "401", description = "Sem sessão da equipa: faça login em POST /api/auth/login")
    @ApiResponse(responseCode = "403", description = "Só administradora, coordenação e gestora do cliente")
    @PreAuthorize("hasAnyRole('ADMINISTRATOR','COORDINATOR','CLIENT_MANAGER')")
    public TechnicalMetricsView technical() {
        return TechnicalMetricsView.from(service.current());
    }

    @GetMapping("/business")
    @Operation(summary = "Indicadores de negócio de um período",
            description = "Utilizações por dia e percentagem de bilhetes de manutenção fechados dentro do prazo no período `from`–`to` (ambos inclusivos). `ticketsOnTimePercent` vem a `null` quando nenhum bilhete foi fechado no período. A resposta só tem valores agregados, sem identificadores de hóspedes nem trajetos (US-E11-01).",
            parameters = {@Parameter(name = "from", in = ParameterIn.QUERY, description = "Primeiro dia do período, AAAA-MM-DD", example = "2026-12-01"), @Parameter(name = "to", in = ParameterIn.QUERY, description = "Último dia do período, AAAA-MM-DD", example = "2026-12-31")})
    @ApiResponse(responseCode = "200", description = "Indicadores do período")
    @ApiResponse(responseCode = "400", description = "Datas em falta ou fora do formato AAAA-MM-DD")
    @ApiResponse(responseCode = "401", description = "Sem sessão da equipa: faça login em POST /api/auth/login")
    @ApiResponse(responseCode = "403", description = "Só administradora, coordenação e gestora do cliente")
    @ApiResponse(responseCode = "422", description = "Período inválido (PERIOD): `from` depois de `to`, ou fora de 2000-01-01 a 2100-12-31")
    @PreAuthorize("hasAnyRole('ADMINISTRATOR','COORDINATOR','CLIENT_MANAGER')")
    public BusinessMetricsView business(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return BusinessMetricsView.from(business.report(new ReportingPeriod(from, to)));
    }
}
