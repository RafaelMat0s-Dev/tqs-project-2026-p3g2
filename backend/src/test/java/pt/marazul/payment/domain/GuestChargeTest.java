package pt.marazul.payment.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GuestChargeTest {
    private static final Instant AT = Instant.parse("2026-12-07T10:30:00Z");
    private static final UUID TRIP = UUID.randomUUID();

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
        GuestCharge charge = GuestCharge.settled(TRIP, "duarte", DepositSettlement.of(chargeCents, 2500), extraAccepted, AT);

        assertThat(charge.status()).isEqualTo(status);
        assertThat(charge.pendingCents()).isEqualTo(pendingCents);
        assertThat(charge.tripId()).isEqualTo(TRIP);
        assertThat(charge.guestId()).isEqualTo("duarte");
        assertThat(charge.settledAt()).isEqualTo(AT);
    }

    @Test
    void aChargeNeedsATripAndAGuest() {
        DepositSettlement settlement = DepositSettlement.of(250, 2500);

        assertThatThrownBy(() -> GuestCharge.settled(null, "duarte", settlement, true, AT))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GuestCharge.settled(TRIP, " ", settlement, true, AT))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
