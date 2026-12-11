package pt.marazul.payment.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GuestChargeTest {
    private static final Instant AT = Instant.parse("2026-12-07T10:30:00Z");
    private static final SettlementPolicy POLICY = new SettlementPolicy(3, Duration.ofMinutes(2));
    private static final UUID TRIP = UUID.randomUUID();

    private static GuestCharge opened(long chargeCents) {
        return GuestCharge.open(TRIP, "duarte", "auth-1", DepositSettlement.of(chargeCents, 2500), AT, POLICY);
    }

    @Test
    void aNewChargeIsSettlingAndOnlyDueAfterTheRetryDelay() {
        GuestCharge charge = opened(250);

        assertThat(charge.status()).isEqualTo(ChargeStatus.SETTLING);
        assertThat(charge.attempts()).isZero();
        assertThat(charge.settledAt()).isNull();
        assertThat(charge.retrying(POLICY)).isTrue();
        assertThat(charge.dueForRetry(AT.plus(Duration.ofSeconds(119)), POLICY)).isFalse();
        assertThat(charge.dueForRetry(AT.plus(Duration.ofMinutes(2)), POLICY)).isTrue();
        assertThat(charge.pendingCents()).isZero();
    }

    @ParameterizedTest(name = "encargo {0}, cobrança à parte aceite {1}: estado {2}, pendente {3}")
    @CsvSource({
            "250, true, CAPTURED, 0",
            "250, false, CAPTURED, 0",
            "2500, false, CAPTURED, 0",
            "2501, true, CHARGED, 0",
            "2501, false, PENDING, 1",
            "5600, true, CHARGED, 0",
            "5600, false, PENDING, 3100"
    })
    void theStatusDependsOnTheSeparateCharge(long chargeCents, boolean extraAccepted, ChargeStatus status,
                                             long pendingCents) {
        GuestCharge charge = opened(chargeCents).settled(extraAccepted, AT);

        assertThat(charge.status()).isEqualTo(status);
        assertThat(charge.isPending()).isEqualTo(status == ChargeStatus.PENDING);
        assertThat(charge.pendingCents()).isEqualTo(pendingCents);
        assertThat(charge.settledAt()).isEqualTo(AT);
        assertThat(charge.attempts()).isEqualTo(1);
        assertThat(charge.retrying(POLICY)).isFalse();
    }

    @Test
    void aFailureCountsTheAttemptKeepsTheErrorAndIsRetriedUntilTheLimit() {
        GuestCharge first = opened(5600).failed("gateway em baixo", AT, POLICY);
        GuestCharge third = first.failed("gateway em baixo", AT, POLICY).failed("x".repeat(600), AT, POLICY);

        assertThat(first.status()).isEqualTo(ChargeStatus.FAILED);
        assertThat(first.attempts()).isEqualTo(1);
        assertThat(first.lastError()).isEqualTo("gateway em baixo");
        assertThat(first.nextAttemptAt()).isEqualTo(AT.plus(Duration.ofMinutes(2)));
        assertThat(first.retrying(POLICY)).isTrue();
        assertThat(third.attempts()).isEqualTo(3);
        assertThat(third.lastError()).hasSize(500);
        assertThat(third.retrying(POLICY)).isFalse();
        assertThat(third.dueForRetry(AT.plus(Duration.ofHours(1)), POLICY)).isFalse();
        assertThat(opened(250).failed(null, AT, POLICY).lastError()).isEqualTo("erro desconhecido");
    }

    @Test
    void aChargeNeedsATripAGuestAndConsistentDates() {
        DepositSettlement settlement = DepositSettlement.of(250, 2500);

        assertThatThrownBy(() -> GuestCharge.open(null, "duarte", "a", settlement, AT, POLICY))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GuestCharge.open(TRIP, " ", "a", settlement, AT, POLICY))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new GuestCharge(TRIP, "duarte", "a", settlement, ChargeStatus.CAPTURED, 1, null, AT,
                AT, null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new GuestCharge(TRIP, "duarte", "a", settlement, ChargeStatus.FAILED, 1, null, AT,
                AT, AT)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aPolicyNeedsAnAttemptAndANonNegativeDelay() {
        assertThatThrownBy(() -> new SettlementPolicy(0, Duration.ZERO)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new SettlementPolicy(1, Duration.ofSeconds(-1)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new SettlementPolicy(1, null)).isInstanceOf(IllegalArgumentException.class);
    }
}
