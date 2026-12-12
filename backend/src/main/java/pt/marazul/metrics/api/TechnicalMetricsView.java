package pt.marazul.metrics.api;

import io.swagger.v3.oas.annotations.media.Schema;
import pt.marazul.metrics.domain.TechnicalSummary;

import java.math.BigDecimal;

@Schema(description = "Indicadores técnicos")
public record TechnicalMetricsView(@Schema(description = "Pedidos HTTP medidos") long requests, @Schema(description = "Latência p95 dos pedidos em milissegundos; `null` sem amostra") Long latencyP95Millis, @Schema(description = "Percentagem de respostas 5xx com uma casa decimal; `null` sem amostra") BigDecimal serverErrorPercent,
                                   @Schema(description = "Atraso p95 entre a leitura da bicicleta e a sua receção, em segundos; `null` sem amostra") BigDecimal telemetryDelayP95Seconds, @Schema(description = "`true` se os erros 5xx ultrapassam o limite do SLO") boolean serverErrorsAboveLimit,
                                   @Schema(description = "`true` se o atraso da telemetria ultrapassa o limite do SLO") boolean telemetryDelayAboveLimit) {
    static TechnicalMetricsView from(TechnicalSummary summary) {
        return new TechnicalMetricsView(
                summary.requests(),
                summary.latencyP95Millis().isPresent() ? summary.latencyP95Millis().getAsLong() : null,
                summary.serverErrorTenthsPercent().isPresent()
                        ? BigDecimal.valueOf(summary.serverErrorTenthsPercent().getAsLong(), 1) : null,
                summary.telemetryDelayP95Millis().isPresent() ? seconds(summary.telemetryDelayP95Millis().getAsLong()) : null,
                summary.serverErrorsAboveLimit(),
                summary.telemetryDelayAboveLimit());
    }

    // 2000 ms -> 2, 2500 ms -> 2.5; sem escala negativa, que o JSON escreveria como 1E+1
    private static BigDecimal seconds(long millis) {
        BigDecimal seconds = BigDecimal.valueOf(millis, 3).stripTrailingZeros();
        return seconds.scale() < 0 ? seconds.setScale(0) : seconds;
    }
}
