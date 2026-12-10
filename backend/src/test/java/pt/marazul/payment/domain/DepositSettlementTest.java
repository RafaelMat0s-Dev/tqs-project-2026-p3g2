package pt.marazul.payment.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import pt.marazul.shared.domain.BusinessRuleViolation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DepositSettlementTest {
    private static final long DEPOSIT = 2500;

    @ParameterizedTest(name = "encargo {0} com caução {1}: captura {2}, liberta {3}, cobra à parte {4}")
    @CsvSource({
            "0, 2500, 0, 2500, 0",
            "250, 2500, 250, 2250, 0",
            "255, 2500, 255, 2245, 0",
            "2499, 2500, 2499, 1, 0",
            "2500, 2500, 2500, 0, 0",
            "2501, 2500, 2500, 0, 1",
            "5600, 2500, 2500, 0, 3100",
            "100, 0, 0, 0, 100"
    })
    void theDepositCoversTheChargeUpToItsAmount(long chargeCents, long depositCents, long captured, long released,
                                               long extra) {
        DepositSettlement settlement = DepositSettlement.of(chargeCents, depositCents);

        assertThat(settlement.capturedCents()).isEqualTo(captured);
        assertThat(settlement.releasedCents()).isEqualTo(released);
        assertThat(settlement.extraCents()).isEqualTo(extra);
    }

    @ParameterizedTest(name = "encargo {0}: o capturado nunca excede a caução e o capturado mais o cobrado é o encargo")
    @CsvSource({"0", "1", "2499", "2500", "2501", "5600", "1000000"})
    void captureNeverExceedsTheDepositAndNothingIsLost(long chargeCents) {
        DepositSettlement settlement = DepositSettlement.of(chargeCents, DEPOSIT);

        assertThat(settlement.capturedCents()).isLessThanOrEqualTo(DEPOSIT);
        assertThat(settlement.capturedCents() + settlement.releasedCents()).isEqualTo(DEPOSIT);
        assertThat(settlement.capturedCents() + settlement.extraCents()).isEqualTo(chargeCents);
    }

    @Test
    void the56EuroTripCaptures25AndCharges31Separately() {
        assertThat(DepositSettlement.of(5600, DEPOSIT)).isEqualTo(new DepositSettlement(5600, 2500, 2500, 0, 3100));
    }

    @ParameterizedTest(name = "encargo {0} e caução {1} são recusados com BR9")
    @CsvSource({"-1, 2500", "250, -1"})
    void negativeAmountsAreBr9Violations(long chargeCents, long depositCents) {
        assertThatThrownBy(() -> DepositSettlement.of(chargeCents, depositCents))
                .isInstanceOfSatisfying(BusinessRuleViolation.class, violation -> assertThat(violation.rule()).isEqualTo("BR9"));
    }
}
