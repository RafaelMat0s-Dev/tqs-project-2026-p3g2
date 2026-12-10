package pt.marazul.payment.application;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

class FakeGateway implements PaymentGateway {
    final List<Map.Entry<String, Long>> captured = new ArrayList<>();
    final List<String> released = new ArrayList<>();
    final List<Map.Entry<String, Long>> charged = new ArrayList<>();
    boolean declineCharges;
    boolean chargesUnavailable;

    @Override
    public String preAuthorize(String customerRef, long amountCents, String paymentMethod) {
        return "auth-" + customerRef;
    }

    @Override
    public void release(String authorizationId) {
        released.add(authorizationId);
    }

    @Override
    public void capture(String authorizationId, long amountCents) {
        captured.add(Map.entry(authorizationId, amountCents));
    }

    @Override
    public void charge(String customerRef, String authorizationId, long amountCents) {
        if (chargesUnavailable) {
            throw new IllegalStateException("gateway indisponível");
        }
        if (declineCharges) {
            throw new PaymentDeclined("recusado");
        }
        charged.add(Map.entry(customerRef, amountCents));
    }

    int calls() {
        return captured.size() + released.size() + charged.size();
    }
}
