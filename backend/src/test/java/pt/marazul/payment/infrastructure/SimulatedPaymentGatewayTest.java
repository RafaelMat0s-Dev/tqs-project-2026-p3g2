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
}
