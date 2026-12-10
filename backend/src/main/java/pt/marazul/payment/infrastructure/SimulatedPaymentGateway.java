package pt.marazul.payment.infrastructure;

import org.springframework.context.annotation.Conditional;
import org.springframework.stereotype.Component;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import pt.marazul.payment.application.PaymentDeclined;
import pt.marazul.payment.application.PaymentGateway;

@Component
@Conditional(SimulatedPaymentEnabled.class)
public class SimulatedPaymentGateway implements PaymentGateway {
    private static final String DECLINED_TOKEN = "tok_chargeDeclined";
    private static final String CHARGE_FAILS_TOKEN = "tok_chargeCustomerFail";
    private static final String AUTHORIZATION_PREFIX = "sim_";
    private static final String CHARGE_FAILS_PREFIX = AUTHORIZATION_PREFIX + "ccf_";

    private record Capture(String idempotencyKey, long capturedCents, long releasedCents) { }

    private final Map<String, Long> authorized = new ConcurrentHashMap<>();
    private final Map<String, Capture> captures = new ConcurrentHashMap<>();
    private final Map<String, Long> charges = new ConcurrentHashMap<>();

    @Override
    public String preAuthorize(String customerRef, long amountCents, String paymentMethod) {
        if (DECLINED_TOKEN.equals(paymentMethod)) {
            throw new PaymentDeclined("A pré-autorização da caução foi recusada.");
        }
        String prefix = CHARGE_FAILS_TOKEN.equals(paymentMethod) ? CHARGE_FAILS_PREFIX : AUTHORIZATION_PREFIX;
        String authorizationId = prefix + UUID.randomUUID();
        authorized.put(authorizationId, amountCents);
        return authorizationId;
    }

    @Override
    public void release(String authorizationId) {
    }

    @Override
    public synchronized void captureAndReleaseRest(String authorizationId, long amountCents, String idempotencyKey) {
        if (amountCents < 0) {
            throw new IllegalArgumentException("O valor a capturar não pode ser negativo.");
        }
        Capture previous = captures.get(authorizationId);
        if (previous != null) {
            if (previous.idempotencyKey().equals(idempotencyKey) && previous.capturedCents() == amountCents) {
                return;
            }
            throw new IllegalStateException("A autorização " + authorizationId + " já foi capturada.");
        }
        Long amount = authorized.get(authorizationId);
        if (amount != null && amountCents > amount) {
            throw new IllegalArgumentException("Não é possível capturar mais do que o valor autorizado.");
        }
        captures.put(authorizationId, new Capture(idempotencyKey, amountCents, amount == null ? 0 : amount - amountCents));
    }

    @Override
    public void chargeApart(String customerRef, String authorizationId, long amountCents, String idempotencyKey) {
        if (amountCents <= 0) {
            throw new IllegalArgumentException("O valor a cobrar tem de ser positivo.");
        }
        if (authorizationId != null && authorizationId.startsWith(CHARGE_FAILS_PREFIX)) {
            throw new PaymentDeclined("A cobrança à parte foi recusada.");
        }
        charges.putIfAbsent(idempotencyKey, amountCents);
    }

    public Optional<Long> capturedCents(String authorizationId) {
        return Optional.ofNullable(captures.get(authorizationId)).map(Capture::capturedCents);
    }

    public Optional<Long> releasedCents(String authorizationId) {
        return Optional.ofNullable(captures.get(authorizationId)).map(Capture::releasedCents);
    }

    public long chargedCents(String idempotencyKey) {
        return charges.getOrDefault(idempotencyKey, 0L);
    }

    public int chargeCount() {
        return charges.size();
    }
}
