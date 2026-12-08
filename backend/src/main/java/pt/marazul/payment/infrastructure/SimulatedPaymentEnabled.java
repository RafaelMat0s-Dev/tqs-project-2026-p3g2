package pt.marazul.payment.infrastructure;

import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.core.env.Profiles;
import org.springframework.core.type.AnnotatedTypeMetadata;

// Em prod o simulador nunca arranca por esquecimento: só com marazul.payment.simulated=true (MARAZUL_PAYMENT_SIMULATED).
class SimulatedPaymentEnabled implements Condition {
    @Override
    public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
        var environment = context.getEnvironment();
        return !environment.acceptsProfiles(Profiles.of("prod"))
                || environment.getProperty("marazul.payment.simulated", Boolean.class, false);
    }
}
