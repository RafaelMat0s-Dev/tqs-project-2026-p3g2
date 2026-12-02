package pt.marazul.network.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import pt.marazul.shared.domain.BusinessRuleViolation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ConsumptionRatesTest {
    @Test
    void zeroIsAValidRate() {
        assertThatCode(() -> new ConsumptionRates(0, 0)).doesNotThrowAnyException();
    }

    @ParameterizedTest(name = "{0} centésimas por km e {1} por metro de subida violam a BR2")
    @CsvSource({"-1, 6", "150, -1"})
    void negativeRatesViolateBr2(int perKm, int perClimbMeter) {
        assertThatThrownBy(() -> new ConsumptionRates(perKm, perClimbMeter))
                .isInstanceOfSatisfying(BusinessRuleViolation.class, error -> assertThat(error.rule()).isEqualTo("BR2"));
    }
}