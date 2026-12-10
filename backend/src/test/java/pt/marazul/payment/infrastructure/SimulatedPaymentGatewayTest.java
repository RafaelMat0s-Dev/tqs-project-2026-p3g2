package pt.marazul.payment.infrastructure;

import org.junit.jupiter.api.Test;
import pt.marazul.payment.application.PaymentDeclined;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SimulatedPaymentGatewayTest {
    private final SimulatedPaymentGateway gateway = new SimulatedPaymentGateway();

    @Test
    void aValidTokenReturnsAnAuthorizationIdWithSimPrefix() {
        assertThat(gateway.preAuthorize("guest-1", 2500, "tok_visa")).startsWith("sim_");
    }

    @Test
    void twoRequestsReturnDifferentIds() {
        assertThat(gateway.preAuthorize("guest-1", 2500, "tok_visa"))
                .isNotEqualTo(gateway.preAuthorize("guest-1", 2500, "tok_visa"));
    }

    @Test
    void theDeclinedTokenThrowsPaymentDeclined() {
        assertThatThrownBy(() -> gateway.preAuthorize("guest-1", 2500, "tok_chargeDeclined"))
                .isInstanceOf(PaymentDeclined.class);
    }

    @Test
    void releasingTheSameIdTwiceDoesNotThrow() {
        String id = gateway.preAuthorize("guest-1", 2500, "tok_visa");
        gateway.release(id);
        assertThatCode(() -> gateway.release(id)).doesNotThrowAnyException();
    }

    @Test
    void releasingAnUnknownIdDoesNotThrow() {
        assertThatCode(() -> gateway.release("sim_unknown")).doesNotThrowAnyException();
    }

    @Test
    void aPartialCaptureReleasesTheRestOfTheAuthorization() {
        String id = gateway.preAuthorize("guest-1", 2500, "tok_visa");

        gateway.captureAndReleaseRest(id, 250, "trip-1:capture");

        assertThat(gateway.capturedCents(id)).contains(250L);
        assertThat(gateway.releasedCents(id)).contains(2250L);
    }

    @Test
    void repeatingACaptureWithTheSameKeyCapturesOnceAndAnotherCaptureIsRefused() {
        String id = gateway.preAuthorize("guest-1", 2500, "tok_visa");
        gateway.captureAndReleaseRest(id, 2500, "trip-1:capture");

        assertThatCode(() -> gateway.captureAndReleaseRest(id, 2500, "trip-1:capture")).doesNotThrowAnyException();
        assertThatThrownBy(() -> gateway.captureAndReleaseRest(id, 100, "trip-2:capture"))
                .isInstanceOf(IllegalStateException.class);
        assertThat(gateway.capturedCents(id)).contains(2500L);
    }

    @Test
    void capturingMoreThanTheAuthorizationIsRefused() {
        String id = gateway.preAuthorize("guest-1", 2500, "tok_visa");

        assertThatThrownBy(() -> gateway.captureAndReleaseRest(id, 2501, "k"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void repeatingASeparateChargeWithTheSameKeyChargesOnce() {
        String id = gateway.preAuthorize("guest-1", 2500, "tok_visa");

        gateway.chargeApart("guest-1", id, 3100, "trip-1:charge");
        gateway.chargeApart("guest-1", id, 3100, "trip-1:charge");

        assertThat(gateway.chargedCents("trip-1:charge")).isEqualTo(3100);
        assertThat(gateway.chargeCount()).isEqualTo(1);
    }

    @Test
    void theChargeCustomerFailTokenAuthorizesTheDepositButDeclinesTheSeparateCharge() {
        String id = gateway.preAuthorize("guest-1", 2500, "tok_chargeCustomerFail");

        assertThatCode(() -> gateway.captureAndReleaseRest(id, 2500, "k")).doesNotThrowAnyException();
        assertThatThrownBy(() -> gateway.chargeApart("guest-1", id, 3100, "c")).isInstanceOf(PaymentDeclined.class);
        assertThat(gateway.chargedCents("c")).isZero();
    }

    @Test
    void negativeOrZeroAmountsAreRefused() {
        String id = gateway.preAuthorize("guest-1", 2500, "tok_visa");
        assertThatThrownBy(() -> gateway.captureAndReleaseRest(id, -1, "k")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> gateway.chargeApart("guest-1", id, 0, "c")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void anUnknownAuthorizationCanBeCapturedWithoutAKnownRest() {
        gateway.captureAndReleaseRest("sim_desconhecida", 250, "k");

        assertThat(gateway.releasedCents("sim_desconhecida")).contains(0L);
    }
}
