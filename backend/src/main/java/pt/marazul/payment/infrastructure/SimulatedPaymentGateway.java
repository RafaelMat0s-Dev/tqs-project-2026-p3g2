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
    private static final String CHARGE_FAILS_TOKEN = "tok_chargeCustomerFail";
    private static final String AUTHORIZATION_PREFIX = "sim_";
    private static final String CHARGE_FAILS_PREFIX = AUTHORIZATION_PREFIX + "ccf_";

    @Override
    public String preAuthorize(String customerRef, long amountCents, String paymentMethod) {
        if (DECLINED_TOKEN.equals(paymentMethod)) {
            throw new PaymentDeclined("A pré-autorização da caução foi recusada.");
        }
        String prefix = CHARGE_FAILS_TOKEN.equals(paymentMethod) ? CHARGE_FAILS_PREFIX : AUTHORIZATION_PREFIX;
        return prefix + UUID.randomUUID();
    }

    @Override
    public void release(String authorizationId) {
    }

    @Override
    public void capture(String authorizationId, long amountCents) {
        if (amountCents < 0) {
            throw new IllegalArgumentException("O valor a capturar não pode ser negativo.");
        }
    }

    @Override
    public void charge(String customerRef, String authorizationId, long amountCents) {
        if (amountCents <= 0) {
            throw new IllegalArgumentException("O valor a cobrar tem de ser positivo.");
        }
        if (authorizationId != null && authorizationId.startsWith(CHARGE_FAILS_PREFIX)) {
            throw new PaymentDeclined("A cobrança à parte foi recusada.");
        }
    }
}
