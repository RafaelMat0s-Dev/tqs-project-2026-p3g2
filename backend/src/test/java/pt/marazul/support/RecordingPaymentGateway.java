package pt.marazul.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import pt.marazul.payment.application.PaymentGateway;
import pt.marazul.payment.infrastructure.SimulatedPaymentGateway;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class RecordingPaymentGateway implements PaymentGateway {
    private final PaymentGateway delegate = new SimulatedPaymentGateway();
    private final List<String> released = new CopyOnWriteArrayList<>();

    @Override
    public String preAuthorize(String customerRef, long amountCents, String paymentMethod) {
        return delegate.preAuthorize(customerRef, amountCents, paymentMethod);
    }

    @Override
    public void release(String authorizationId) {
        delegate.release(authorizationId);
        released.add(authorizationId);
    }

    public List<String> released() {
        return List.copyOf(released);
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
