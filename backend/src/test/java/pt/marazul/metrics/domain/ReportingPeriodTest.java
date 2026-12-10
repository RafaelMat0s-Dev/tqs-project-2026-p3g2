package pt.marazul.metrics.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import pt.marazul.shared.domain.BusinessRuleViolation;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ReportingPeriodTest {
    private static final ZoneId LISBON = ZoneId.of("Europe/Lisbon");

    private static ReportingPeriod period(String from, String to) {
        return new ReportingPeriod(LocalDate.parse(from), LocalDate.parse(to));
    }

    @ParameterizedTest
    @CsvSource({
            "2026-01-10, 2026-01-10, 1",
            "2026-01-01, 2026-01-31, 31",
            "2026-02-01, 2026-02-28, 28",
            "2028-02-01, 2028-02-29, 29",
            "2026-12-31, 2027-01-01, 2",
            "2026-03-29, 2026-03-29, 1",
            "2026-10-25, 2026-10-25, 1"})
    void daysAreCountedInclusively(String from, String to, int days) {
        assertThat(period(from, to).days()).isEqualTo(days);
    }

    @Test
    void startIsMidnightOfTheFirstDayInLisbonWinterTime() {
        assertThat(period("2026-01-01", "2026-01-31").startInclusive(LISBON)).isEqualTo(Instant.parse("2026-01-01T00:00:00Z"));
    }

    @Test
    void endIsMidnightAfterTheLastDay() {
        assertThat(period("2026-01-01", "2026-01-31").endExclusive(LISBON)).isEqualTo(Instant.parse("2026-02-01T00:00:00Z"));
    }

    @Test
    void inSummerLisbonMidnightIsOneHourBeforeUtcMidnight() {
        ReportingPeriod july = period("2026-07-01", "2026-07-31");
        assertThat(july.startInclusive(LISBON)).isEqualTo(Instant.parse("2026-06-30T23:00:00Z"));
        assertThat(july.endExclusive(LISBON)).isEqualTo(Instant.parse("2026-07-31T23:00:00Z"));
    }

    @Test
    void aSingleDayIsTheHalfOpenRangeOfThatDay() {
        ReportingPeriod day = period("2026-01-10", "2026-01-10");
        assertThat(Duration.between(day.startInclusive(LISBON), day.endExclusive(LISBON))).isEqualTo(Duration.ofHours(24));
    }

    @ParameterizedTest
    @CsvSource({"2026-03-29, 23", "2026-10-25, 25"})
    void aClockChangeDayHas23Or25HoursButCountsAsOneDay(String day, long hours) {
        ReportingPeriod period = period(day, day);
        assertThat(period.days()).isEqualTo(1);
        assertThat(Duration.between(period.startInclusive(LISBON), period.endExclusive(LISBON))).isEqualTo(Duration.ofHours(hours));
    }

    @Test
    void fromAfterToViolatesThePeriodRule() {
        assertThatThrownBy(() -> period("2026-02-01", "2026-01-31"))
                .isInstanceOf(BusinessRuleViolation.class)
                .satisfies(e -> assertThat(((BusinessRuleViolation) e).rule()).isEqualTo("PERIOD"));
    }

    @Test
    void aMissingFromViolatesThePeriodRule() {
        assertThatThrownBy(() -> new ReportingPeriod(null, LocalDate.parse("2026-01-31")))
                .isInstanceOf(BusinessRuleViolation.class);
    }

    @Test
    void aMissingToViolatesThePeriodRule() {
        assertThatThrownBy(() -> new ReportingPeriod(LocalDate.parse("2026-01-01"), null))
                .isInstanceOf(BusinessRuleViolation.class);
    }

    @ParameterizedTest
    @CsvSource({"1999-12-31,2026-01-31", "2000-01-01,2101-01-01", "2020-01-01,+999999999-12-31",
            "-999999999-01-01,+999999999-12-31"})
    void datesOutsideTheSupportedYearsViolateThePeriodRule(String from, String to) {
        assertThatThrownBy(() -> period(from, to))
                .isInstanceOf(BusinessRuleViolation.class)
                .satisfies(e -> assertThat(((BusinessRuleViolation) e).rule()).isEqualTo("PERIOD"));
    }

    @Test
    void theFirstAndLastSupportedDaysAreAccepted() {
        ReportingPeriod period = period("2000-01-01", "2100-12-31");

        assertThat(period.days()).isEqualTo(36890);
        assertThat(period.endExclusive(LISBON)).isEqualTo(Instant.parse("2101-01-01T00:00:00Z"));
    }
}
