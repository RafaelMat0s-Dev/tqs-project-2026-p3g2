package pt.marazul.metrics.application;

import org.junit.jupiter.api.Test;
import pt.marazul.metrics.application.TicketResolutionPort.TicketResolution;
import pt.marazul.metrics.domain.ReportingPeriod;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class BusinessMetricsServiceTest {
    private final List<Instant[]> tripCalls = new ArrayList<>();
    private final List<Instant[]> ticketCalls = new ArrayList<>();
    private long uses;
    private TicketResolution tickets = new TicketResolution(0, 0);

    private final BusinessMetricsService service = new BusinessMetricsService(
            (from, to) -> {
                tripCalls.add(new Instant[]{from, to});
                return uses;
            },
            (from, to) -> {
                ticketCalls.add(new Instant[]{from, to});
                return tickets;
            });

    private static ReportingPeriod period(String from, String to) {
        return new ReportingPeriod(LocalDate.parse(from), LocalDate.parse(to));
    }

    @Test
    void januaryIsQueriedFromLisbonMidnightToTheFollowingMidnightInUtc() {
        service.report(period("2026-01-01", "2026-01-31"));

        assertThat(tripCalls).singleElement().satisfies(call -> {
            assertThat(call[0]).isEqualTo(Instant.parse("2026-01-01T00:00:00Z"));
            assertThat(call[1]).isEqualTo(Instant.parse("2026-02-01T00:00:00Z"));
        });
    }

    @Test
    void aSummerPeriodIsConvertedWithTheSummerOffset() {
        service.report(period("2026-07-01", "2026-07-31"));

        assertThat(tripCalls).singleElement().satisfies(call -> {
            assertThat(call[0]).isEqualTo(Instant.parse("2026-06-30T23:00:00Z"));
            assertThat(call[1]).isEqualTo(Instant.parse("2026-07-31T23:00:00Z"));
        });
    }

    @Test
    void ticketsAreQueriedForTheSameInstantsAsTrips() {
        service.report(period("2026-07-01", "2026-07-31"));

        assertThat(ticketCalls).hasSize(1);
        assertThat(ticketCalls.get(0)).containsExactly(tripCalls.get(0));
    }

    @Test
    void thousandTwoHundredSeventyOneUsesInThirtyOneDaysAreFortyOnePerDay() {
        uses = 1271;

        BusinessMetrics metrics = service.report(period("2026-01-01", "2026-01-31"));

        assertThat(metrics.uses()).isEqualTo(1271);
        assertThat(metrics.usesPerDay()).isEqualByComparingTo("41.0");
        assertThat(metrics.usesPerDay().scale()).isEqualTo(1);
    }

    @Test
    void eighteenOfNineteenTicketsOnTimeIsNinetyFourPointSevenPercent() {
        tickets = new TicketResolution(19, 18);

        BusinessMetrics metrics = service.report(period("2026-01-01", "2026-01-31"));

        assertThat(metrics.ticketsClosed()).isEqualTo(19);
        assertThat(metrics.ticketsOnTime()).isEqualTo(18);
        assertThat(metrics.ticketsOnTimePercent()).hasValueSatisfying(p -> assertThat(p).isEqualByComparingTo("94.7"));
    }

    @Test
    void withoutClosedTicketsThePercentIsAbsentAndTheCountsAreZero() {
        BusinessMetrics metrics = service.report(period("2026-01-01", "2026-01-31"));

        assertThat(metrics.ticketsClosed()).isZero();
        assertThat(metrics.ticketsOnTime()).isZero();
        assertThat(metrics.ticketsOnTimePercent()).isEmpty();
    }

    @Test
    void noTripsGiveZeroUsesPerDay() {
        BusinessMetrics metrics = service.report(period("2026-01-01", "2026-01-31"));

        assertThat(metrics.uses()).isZero();
        assertThat(metrics.usesPerDay()).isEqualByComparingTo("0.0");
    }

    @Test
    void theReportKeepsThePeriod() {
        ReportingPeriod period = period("2026-01-01", "2026-01-31");
        assertThat(service.report(period).period()).isEqualTo(period);
    }
}
