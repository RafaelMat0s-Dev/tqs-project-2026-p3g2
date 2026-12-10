package pt.marazul.metrics.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ServiceIndicatorsTest {
    @ParameterizedTest
    @CsvSource({
            "1271, 31, 41.0",
            "0, 31, 0.0",
            "1, 1, 1.0",
            "1, 3, 0.3",
            "2, 3, 0.7",
            "1, 20, 0.1",
            "3, 40, 0.1",
            "1, 40, 0.0",
            "29, 28, 1.0",
            "10, 4, 2.5"})
    void usesPerDayHasOneDecimalRoundedHalfUp(long uses, int days, String expected) {
        BigDecimal result = ServiceIndicators.usesPerDay(uses, days);
        assertThat(result.scale()).isEqualTo(1);
        assertThat(result).isEqualByComparingTo(expected);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void usesPerDayNeedsAtLeastOneDay(int days) {
        assertThatThrownBy(() -> ServiceIndicators.usesPerDay(10, days)).isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @CsvSource({
            "19, 18, 94.7",
            "3, 1, 33.3",
            "3, 2, 66.7",
            "8, 1, 12.5",
            "1000, 1, 0.1",
            "2000, 1, 0.1",
            "4000, 1, 0.0",
            "5, 5, 100.0",
            "5, 0, 0.0",
            "1, 1, 100.0"})
    void onTimePercentHasOneDecimalRoundedHalfUp(int closed, int onTime, String expected) {
        BigDecimal result = ServiceIndicators.onTimePercent(closed, onTime).orElseThrow();
        assertThat(result.scale()).isEqualTo(1);
        assertThat(result).isEqualByComparingTo(expected);
    }

    @Test
    void withoutClosedTicketsThereIsNoDataInsteadOfZeroPercent() {
        assertThat(ServiceIndicators.onTimePercent(0, 0)).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({"5, 6", "0, 1", "-1, 0", "5, -1"})
    void inconsistentCountsAreRejected(int closed, int onTime) {
        assertThatThrownBy(() -> ServiceIndicators.onTimePercent(closed, onTime))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
