package pt.marazul.metrics.api;

import io.swagger.v3.oas.annotations.media.Schema;
import pt.marazul.metrics.application.BusinessMetrics;

import java.math.BigDecimal;
import java.time.LocalDate;

@Schema(description = "Indicadores de negócio de um período")
public record BusinessMetricsView(@Schema(description = "Primeiro dia do período") LocalDate from, @Schema(description = "Último dia do período") LocalDate to, @Schema(description = "Número de dias do período") int days, @Schema(description = "Viagens iniciadas no período") long uses, @Schema(description = "Utilizações por dia (viagens a dividir pelos dias do período)") BigDecimal usesPerDay,
                                  @Schema(description = "Bilhetes de manutenção fechados no período") int ticketsClosed, @Schema(description = "Desses, os fechados até ao prazo") int ticketsOnTime, @Schema(description = "Percentagem fechada no prazo; `null` se não fechou nenhum") BigDecimal ticketsOnTimePercent) {
    static BusinessMetricsView from(BusinessMetrics metrics) {
        return new BusinessMetricsView(metrics.period().from(), metrics.period().to(), metrics.period().days(),
                metrics.uses(), metrics.usesPerDay(), metrics.ticketsClosed(), metrics.ticketsOnTime(),
                metrics.ticketsOnTimePercent().orElse(null));
    }
}
