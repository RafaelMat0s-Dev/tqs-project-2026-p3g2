package pt.marazul.payment.infrastructure;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import pt.marazul.payment.application.PaymentGateway;

import static org.assertj.core.api.Assertions.assertThat;

class SimulatedPaymentGatewayProfileTest {

    @ParameterizedTest(name = "com o perfil {0} há gateway simulado: {1}")
    @CsvSource({"demo, true", "test, true", "prod, false"})
    void theSimulatedGatewayNeverRunsInProduction(String profile, boolean registered) {
        try (var context = new AnnotationConfigApplicationContext()) {
            context.getEnvironment().setActiveProfiles(profile);
            context.register(SimulatedPaymentGateway.class);
            context.refresh();

            assertThat(context.getBeanNamesForType(PaymentGateway.class)).hasSize(registered ? 1 : 0);
        }
    }
}
