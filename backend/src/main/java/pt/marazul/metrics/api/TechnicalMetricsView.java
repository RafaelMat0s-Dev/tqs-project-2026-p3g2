package pt.marazul.metrics.api;

import pt.marazul.metrics.domain.TechnicalSummary;

import java.math.BigDecimal;

public record TechnicalMetricsView(long requests, Long latencyP95Millis, BigDecimal serverErrorPercent,
                                   BigDecimal telemetryDelayP95Seconds, boolean serverErrorsAboveLimit,
                                   boolean telemetryDelayAboveLimit) {
    static TechnicalMetricsView from(TechnicalSummary summary) {
        throw new UnsupportedOperationException("SCRUM-37");
    }
}
