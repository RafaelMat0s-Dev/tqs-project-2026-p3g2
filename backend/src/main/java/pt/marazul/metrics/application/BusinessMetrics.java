package pt.marazul.metrics.application;

import pt.marazul.metrics.domain.ReportingPeriod;

import java.math.BigDecimal;
import java.util.Optional;

public record BusinessMetrics(ReportingPeriod period, long uses, BigDecimal usesPerDay, int ticketsClosed,
                              int ticketsOnTime, Optional<BigDecimal> ticketsOnTimePercent) {
}
