package pt.marazul.metrics.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SloLimitsTest {
    @Test
    @DisplayName("os limites são os da especificação: 5 s e 1 %")
    void limitsMatchSpecification() {
        assertThat(SloLimits.TELEMETRY_DELAY_MILLIS).isEqualTo(5000);
        assertThat(SloLimits.SERVER_ERROR_PERCENT).isEqualTo(1);
    }
}
