package pt.marazul.payment.application;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

class FakeGateway implements PaymentGateway {
    final List<Map.Entry<String, Long>> captured = new ArrayList<>();
    final List<String> released = new ArrayList<>();
    final List<Map.Entry<String, Long>> charged = new ArrayList<>();
    final List<String> keys = new ArrayList<>();
    final AtomicInteger unavailableCalls = new AtomicInteger();
    boolean declineCharges;
    boolean chargesUnavailable;

    void unavailableFor(int calls) {
        unavailableCalls.set(calls);
    }

    private void maybeDown() {
        if (unavailableCalls.getAndUpdate(n -> Math.max(0, n - 1)) > 0) {
            throw new IllegalStateException("gateway indisponível");
        }
    }

    @Override
    public String preAuthorize(String customerRef, long amountCents, String paymentMethod) {
        return "auth-" + customerRef;
    }

    @Override
    public void release(String authorizationId) {
        maybeDown();
        released.add(authorizationId);
    }

    @Override
    public void captureAndReleaseRest(String authorizationId, long amountCents, String idempotencyKey) {
        maybeDown();
        keys.add(idempotencyKey);
        captured.add(Map.entry(authorizationId, amountCents));
    }

    @Override
    public void chargeApart(String customerRef, String authorizationId, long amountCents, String idempotencyKey) {
        if (chargesUnavailable) {
            throw new IllegalStateException("gateway indisponível");
        }
        if (declineCharges) {
            throw new PaymentDeclined("recusado");
        }
        keys.add(idempotencyKey);
        charged.add(Map.entry(customerRef, amountCents));
    }

    int calls() {
        return captured.size() + released.size() + charged.size();
    }
}
