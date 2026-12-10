package pt.marazul.metrics.application;

import pt.marazul.metrics.application.TicketResolutionPort.TicketResolution;
import pt.marazul.metrics.domain.ReportingPeriod;
import pt.marazul.metrics.domain.ServiceIndicators;
import java.time.Instant;
import java.time.ZoneId;

public class BusinessMetricsService {
    private static final ZoneId OPERATING_ZONE = ZoneId.of("Europe/Lisbon");

    private final TripUsagePort trips;
    private final TicketResolutionPort tickets;

    public BusinessMetricsService(TripUsagePort trips, TicketResolutionPort tickets) {
        this.trips = trips;
        this.tickets = tickets;
    }

    public BusinessMetrics report(ReportingPeriod period) {
        Instant from = period.startInclusive(OPERATING_ZONE);
        Instant to = period.endExclusive(OPERATING_ZONE);
        long uses = trips.startedBetween(from, to);
        TicketResolution resolution = tickets.closedBetween(from, to);
        return new BusinessMetrics(period, uses, ServiceIndicators.usesPerDay(uses, period.days()),
                resolution.closed(), resolution.onTime(),
                ServiceIndicators.onTimePercent(resolution.closed(), resolution.onTime()));
    }
}
