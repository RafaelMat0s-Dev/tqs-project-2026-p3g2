package pt.marazul.booking.infrastructure;

import org.springframework.stereotype.Component;
import pt.marazul.booking.application.DepositPort;
import pt.marazul.booking.application.DepositRefused;
import pt.marazul.payment.api.DepositDeclined;
import pt.marazul.payment.api.PaymentFacade;

// provisório: substituído na Task 5
@Component
public class PaymentDepositAdapter implements DepositPort {
    private final PaymentFacade payment;

    public PaymentDepositAdapter(PaymentFacade payment) {
        this.payment = payment;
    }

    @Override
    public String preAuthorize(String guestId, long amountCents, String paymentMethod) {
        try {
            return payment.preAuthorizeDeposit(guestId, amountCents, paymentMethod);
        } catch (DepositDeclined e) {
            throw new DepositRefused(e.getMessage());
        }
    }

    @Override
    public void release(String authorizationId) {
        payment.releaseDeposit(authorizationId);
    }
}
