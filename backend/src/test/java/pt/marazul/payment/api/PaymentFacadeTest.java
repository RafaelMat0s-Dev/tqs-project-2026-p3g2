package pt.marazul.payment.api;

import org.junit.jupiter.api.Test;
import pt.marazul.payment.infrastructure.SimulatedPaymentGateway;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PaymentFacadeTest {
    private final PaymentFacade facade = new PaymentFacade(new SimulatedPaymentGateway());

    @Test
    void preAuthorizingWithAValidTokenReturnsTheAuthorizationId() {
        assertThat(facade.preAuthorizeDeposit("guest-1", 2500, "tok_visa")).startsWith("sim_");
    }

    @Test
    void preAuthorizingWithTheDeclinedTokenThrowsDepositDeclined() {
        assertThatThrownBy(() -> facade.preAuthorizeDeposit("guest-1", 2500, "tok_chargeDeclined"))
                .isInstanceOf(DepositDeclined.class);
    }

    @Test
    void releasingTheDepositTwiceDoesNotThrow() {
        String id = facade.preAuthorizeDeposit("guest-1", 2500, "tok_visa");
        facade.releaseDeposit(id);
        assertThatCode(() -> facade.releaseDeposit(id)).doesNotThrowAnyException();
    }
}
