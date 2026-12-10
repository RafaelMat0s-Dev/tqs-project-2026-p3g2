package pt.marazul.metrics.api;

import pt.marazul.metrics.application.BusinessMetrics;

import java.math.BigDecimal;
import java.time.LocalDate;

public record BusinessMetricsView(LocalDate from, LocalDate to, int days, long uses, BigDecimal usesPerDay,
                                  int ticketsClosed, int ticketsOnTime, BigDecimal ticketsOnTimePercent) {
    static BusinessMetricsView from(BusinessMetrics metrics) {
        return new BusinessMetricsView(metrics.period().from(), metrics.period().to(), metrics.period().days(),
                metrics.uses(), metrics.usesPerDay(), metrics.ticketsClosed(), metrics.ticketsOnTime(),
                metrics.ticketsOnTimePercent().orElse(null));
    }
}
