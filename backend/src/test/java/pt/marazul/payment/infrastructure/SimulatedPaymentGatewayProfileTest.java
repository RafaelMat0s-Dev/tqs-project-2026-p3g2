package pt.marazul.payment.infrastructure;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.test.util.TestPropertyValues;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import pt.marazul.payment.application.PaymentGateway;

import static org.assertj.core.api.Assertions.assertThat;

class SimulatedPaymentGatewayProfileTest {

    // A coluna «simulated» é o valor de marazul.payment.simulated (vazio = não definido).
    @ParameterizedTest(name = "perfil {0}, simulated={1}: há gateway simulado = {2}")
    @CsvSource(value = {
            "demo,,true",
            "test,,true",
            "demo,false,true",
            "prod,,false",
            "prod,false,false",
            "prod,'',false",
            "prod,true,true"})
    void theSimulatedGatewayRunsInProductionOnlyWhenExplicitlyEnabled(String profile, String simulated, boolean registered) {
        try (var context = new AnnotationConfigApplicationContext()) {
            context.getEnvironment().setActiveProfiles(profile);
            if (simulated != null) {
                TestPropertyValues.of("marazul.payment.simulated=" + simulated).applyTo(context);
            }
            context.register(SimulatedPaymentGateway.class);
            context.refresh();

            assertThat(context.getBeanNamesForType(PaymentGateway.class)).hasSize(registered ? 1 : 0);
        }
    }
}
