package pt.marazul.payment.infrastructure;

import org.springframework.context.annotation.Conditional;
import org.springframework.stereotype.Component;
import java.util.UUID;
import pt.marazul.payment.application.PaymentDeclined;
import pt.marazul.payment.application.PaymentGateway;

@Component
@Conditional(SimulatedPaymentEnabled.class)
public class SimulatedPaymentGateway implements PaymentGateway {
    private static final String DECLINED_TOKEN = "tok_chargeDeclined";

    @Override
    public String preAuthorize(String customerRef, long amountCents, String paymentMethod) {
        if (DECLINED_TOKEN.equals(paymentMethod)) {
            throw new PaymentDeclined("A pré-autorização da caução foi recusada.");
        }
        return "sim_" + UUID.randomUUID();
    }

    @Override
    public void release(String authorizationId) {
    }
}
