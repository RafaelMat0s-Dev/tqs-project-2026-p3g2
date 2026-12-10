package pt.marazul.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import pt.marazul.payment.application.PaymentDeclined;
import pt.marazul.payment.application.PaymentGateway;
import pt.marazul.payment.infrastructure.SimulatedPaymentGateway;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;

public class RecordingPaymentGateway implements PaymentGateway {
    private final PaymentGateway delegate = new SimulatedPaymentGateway();
    private final List<String> released = new CopyOnWriteArrayList<>();
    private final List<Map.Entry<String, Long>> captured = new CopyOnWriteArrayList<>();
    private final List<Map.Entry<String, Long>> charged = new CopyOnWriteArrayList<>();
    private final AtomicBoolean declineSeparateCharges = new AtomicBoolean();

    @Override
    public String preAuthorize(String customerRef, long amountCents, String paymentMethod) {
        return delegate.preAuthorize(customerRef, amountCents, paymentMethod);
    }

    @Override
    public void release(String authorizationId) {
        delegate.release(authorizationId);
        released.add(authorizationId);
    }

    @Override
    public void capture(String authorizationId, long amountCents) {
        delegate.capture(authorizationId, amountCents);
        captured.add(Map.entry(authorizationId, amountCents));
    }

    @Override
    public void charge(String customerRef, String authorizationId, long amountCents) {
        if (declineSeparateCharges.get()) {
            throw new PaymentDeclined("A cobrança à parte foi recusada.");
        }
        delegate.charge(customerRef, authorizationId, amountCents);
        charged.add(Map.entry(customerRef, amountCents));
    }

    public List<String> released() {
        return List.copyOf(released);
    }

    public List<Map.Entry<String, Long>> captured() {
        return List.copyOf(captured);
    }

    public List<Map.Entry<String, Long>> charged() {
        return List.copyOf(charged);
    }

    public void declineSeparateCharges(boolean decline) {
        declineSeparateCharges.set(decline);
    }

    @TestConfiguration(proxyBeanMethods = false)
    public static class Configuration {
        @Bean
        @Primary
        RecordingPaymentGateway recordingPaymentGateway() {
            return new RecordingPaymentGateway();
        }
    }
}
