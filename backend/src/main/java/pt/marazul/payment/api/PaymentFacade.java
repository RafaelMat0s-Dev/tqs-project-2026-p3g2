package pt.marazul.payment.api;

import org.springframework.stereotype.Component;
import pt.marazul.payment.application.PaymentGateway;

@Component
public class PaymentFacade {
    private final PaymentGateway gateway;

    public PaymentFacade(PaymentGateway gateway) {
        this.gateway = gateway;
    }

    public String preAuthorizeDeposit(String guestId, long amountCents, String paymentMethod) {
        throw new UnsupportedOperationException("SCRUM-28 Task 2");
    }

    public void releaseDeposit(String authorizationId) {
        throw new UnsupportedOperationException("SCRUM-28 Task 2");
    }
}
