package pt.marazul.trip.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ReturnPolicyTest {
    @Test
    void keepsTheRadiusAndTheOperatorContact() {
        ReturnPolicy policy = new ReturnPolicy(1000, "operacoes@marazul.test");

        assertThat(policy.alternativeHubRadiusMeters()).isEqualTo(1000);
        assertThat(policy.operatorContact()).isEqualTo("operacoes@marazul.test");
    }

    @ParameterizedTest
    @ValueSource(longs = {1, 1000})
    void anyPositiveRadiusIsAccepted(long radius) {
        assertThat(new ReturnPolicy(radius, "operacoes@marazul.test").alternativeHubRadiusMeters()).isEqualTo(radius);
    }

    @ParameterizedTest
    @ValueSource(longs = {0, -1})
    void theRadiusMustBePositive(long radius) {
        assertThatThrownBy(() -> new ReturnPolicy(radius, "operacoes@marazul.test"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = "   ")
    void theOperatorContactIsRequired(String contact) {
        assertThatThrownBy(() -> new ReturnPolicy(1000, contact)).isInstanceOf(IllegalArgumentException.class);
    }
}
