package pt.marazul.payment.api;

import org.springframework.stereotype.Component;
import pt.marazul.payment.application.PaymentDeclined;
import pt.marazul.payment.application.PaymentGateway;

@Component
public class PaymentFacade {
    private final PaymentGateway gateway;

    public PaymentFacade(PaymentGateway gateway) {
        this.gateway = gateway;
    }

    public String preAuthorizeDeposit(String guestId, long amountCents, String paymentMethod) {
        try {
            return gateway.preAuthorize(guestId, amountCents, paymentMethod);
        } catch (PaymentDeclined e) {
            throw new DepositDeclined(e.getMessage());
        }
    }

    public void releaseDeposit(String authorizationId) {
        gateway.release(authorizationId);
    }
}
