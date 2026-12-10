package pt.marazul.metrics.infrastructure;

import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import pt.marazul.metrics.application.BusinessMetricsService;
import pt.marazul.metrics.application.TechnicalMetricsService;
import pt.marazul.metrics.application.TicketResolutionPort;
import pt.marazul.metrics.application.TripUsagePort;
import pt.marazul.maintenance.api.TicketStatistics;
import pt.marazul.trip.api.TripStatistics;
import pt.marazul.metrics.domain.MetricsWindow;

import java.time.Clock;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
public class MetricsConfiguration {
    @Bean
    MetricsWindow metricsWindow() {
        return new MetricsWindow();
    }

    @Bean
    MicrometerSnapshotSource micrometerSnapshotSource(MeterRegistry registry) {
        return new MicrometerSnapshotSource(registry);
    }

    @Bean
    TechnicalMetricsService technicalMetricsService(MicrometerSnapshotSource source, MetricsWindow window, Clock clock) {
        return new TechnicalMetricsService(source, window, clock);
    }

    @Bean
    TripUsagePort tripUsagePort(TripStatistics statistics) {
        return new TripStatisticsAdapter(statistics);
    }

    @Bean
    TicketResolutionPort ticketResolutionPort(TicketStatistics statistics) {
        return new TicketStatisticsAdapter(statistics);
    }

    @Bean
    BusinessMetricsService businessMetricsService(TripUsagePort trips, TicketResolutionPort tickets) {
        return new BusinessMetricsService(trips, tickets);
    }
}
