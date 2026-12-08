package pt.marazul.metrics.api;

import pt.marazul.metrics.domain.TechnicalSummary;

import java.math.BigDecimal;

public record TechnicalMetricsView(long requests, Long latencyP95Millis, BigDecimal serverErrorPercent,
                                   BigDecimal telemetryDelayP95Seconds, boolean serverErrorsAboveLimit,
                                   boolean telemetryDelayAboveLimit) {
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
