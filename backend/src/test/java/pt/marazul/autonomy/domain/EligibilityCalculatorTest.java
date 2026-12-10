package pt.marazul.autonomy.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class EligibilityCalculatorTest {

    @ParameterizedTest(name = "consumo {0} + margem {1} exige {2} %")
    @CsvSource({
            "141, 150, 30",
            "150, 150, 30",
            "151, 150, 31",
            "140, 150, 29",
            "141, 0, 15",
            "0, 150, 15",
            "0, 0, 0",
            "1, 0, 1",
            "1000, 0, 100"
    })
    void requiredBatteryIsTheCeilingOfTheSum(int consumption, int margin, int expected) {
        assertThat(EligibilityCalculator.requiredBatteryPercentage(consumption, margin)).isEqualTo(expected);
    }

    @ParameterizedTest(name = "{0} % com consumo 141 e margem 150: {1}")
    @CsvSource({"28, false", "29, false", "30, true", "31, true"})
    void boundaryAt29And30PercentForTheRibeiraRoute(int battery, boolean expected) {
        assertThat(EligibilityCalculator.isEligible(battery, 141, 150)).isEqualTo(expected);
    }

    @ParameterizedTest(name = "{0} % com consumo 150 e margem 150: {1}")
    @CsvSource({"29, false", "30, true", "31, true"})
    void exactIntegerLimitAcceptsEqual(int battery, boolean expected) {
        assertThat(EligibilityCalculator.isEligible(battery, 150, 150)).isEqualTo(expected);
    }

    @ParameterizedTest(name = "{0} % com consumo 141 e margem 0: {1}")
    @CsvSource({"13, false", "14, false", "15, true"})
    void zeroMarginUsesOnlyTheConsumption(int battery, boolean expected) {
        assertThat(EligibilityCalculator.isEligible(battery, 141, 0)).isEqualTo(expected);
    }

    @ParameterizedTest(name = "{0} % com consumo 0 e margem 150: {1}")
    @CsvSource({"14, false", "15, true"})
    void zeroConsumptionUsesOnlyTheMargin(int battery, boolean expected) {
        assertThat(EligibilityCalculator.isEligible(battery, 0, 150)).isEqualTo(expected);
    }

    @ParameterizedTest(name = "{0} %: {1}")
    @CsvSource({"0, true", "100, true"})
    void nothingRequiredIsAlwaysEligible(int battery, boolean expected) {
        assertThat(EligibilityCalculator.isEligible(battery, 0, 0)).isEqualTo(expected);
    }

    @ParameterizedTest(name = "consumo {0}, margem {1}")
    @CsvSource({"-1, 150", "141, -1", "-1, -1"})
    void negativeValuesAreRejected(int consumption, int margin) {
        assertThatThrownBy(() -> EligibilityCalculator.requiredBatteryPercentage(consumption, margin))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> EligibilityCalculator.isEligible(50, consumption, margin))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest(name = "bateria {0} %")
    @CsvSource({"-1", "101"})
    void batteryOutsideZeroToHundredIsRejected(int battery) {
        assertThatThrownBy(() -> EligibilityCalculator.isEligible(battery, 141, 150))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest(name = "{0} % com exigência 243: violada = {1}")
    @CsvSource({"24, true", "25, false"})
    void theReturnRequirementOf243IsBreachedBelow25Percent(int battery, boolean breached) {
        assertThat(EligibilityCalculator.isBreached(battery, 243)).isEqualTo(breached);
    }

    @ParameterizedTest(name = "{0} % com exigência 150: violada = {1}")
    @CsvSource({"14, true", "15, false"})
    void theReturnRequirementOf150IsBreachedBelow15Percent(int battery, boolean breached) {
        assertThat(EligibilityCalculator.isBreached(battery, 150)).isEqualTo(breached);
    }

    @ParameterizedTest(name = "{0} % com exigência 93: violada = {1}")
    @CsvSource({"9, true", "10, false"})
    void theReturnRequirementOf93IsBreachedBelow10Percent(int battery, boolean breached) {
        assertThat(EligibilityCalculator.isBreached(battery, 93)).isEqualTo(breached);
    }

    @ParameterizedTest(name = "ida {0} + regresso {1} + margem {2} exige {3} %")
    @CsvSource({
            "339, 93, 150, 59",
            "340, 110, 150, 60",
            "341, 110, 150, 61",
            "0, 0, 150, 15",
            "339, 0, 150, 49"
    })
    void roundTripRequiresTheCeilingOfOutboundPlusReturnPlusMargin(int outbound, int back, int margin, int expected) {
        assertThat(EligibilityCalculator.requiredRoundTripPercentage(outbound, back, margin)).isEqualTo(expected);
    }

    @ParameterizedTest(name = "Miradouro (33,9 + 9,3 + 15 = 58,2 pp) com {0} %: {1}")
    @CsvSource({"57, false", "58, false", "59, true", "60, true"})
    void boundaryAt58And59PercentForTheMiradouroRoundTrip(int battery, boolean expected) {
        assertThat(EligibilityCalculator.isEligibleForRoundTrip(battery, 339, 93, 150)).isEqualTo(expected);
    }

    @ParameterizedTest(name = "ida e volta de 60,0 pp com {0} %: {1}")
    @CsvSource({"59, false", "60, true"})
    void roundTripExactIntegerLimitAcceptsEqual(int battery, boolean expected) {
        assertThat(EligibilityCalculator.isEligibleForRoundTrip(battery, 340, 110, 150)).isEqualTo(expected);
    }

    @ParameterizedTest(name = "ida {0}, regresso {1}, margem {2}")
    @CsvSource({"-1, 93, 150", "339, -1, 150", "339, 93, -1"})
    void roundTripRejectsNegativeValues(int outbound, int back, int margin) {
        assertThatThrownBy(() -> EligibilityCalculator.requiredRoundTripPercentage(outbound, back, margin))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> EligibilityCalculator.isEligibleForRoundTrip(59, outbound, back, margin))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest(name = "bateria {0} %")
    @CsvSource({"-1", "101"})
    void roundTripBatteryOutsideZeroToHundredIsRejected(int battery) {
        assertThatThrownBy(() -> EligibilityCalculator.isEligibleForRoundTrip(battery, 339, 93, 150))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
