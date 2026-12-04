package pt.marazul.payment.infrastructure;

import org.springframework.stereotype.Component;
import pt.marazul.payment.application.PaymentGateway;

@Component
public class SimulatedPaymentGateway implements PaymentGateway {
    @Override
    public String preAuthorize(String customerRef, long amountCents, String paymentMethod) {
        throw new UnsupportedOperationException("SCRUM-28 Task 2");
    }

    @Override
    public void release(String authorizationId) {
        throw new UnsupportedOperationException("SCRUM-28 Task 2");
    }
}
