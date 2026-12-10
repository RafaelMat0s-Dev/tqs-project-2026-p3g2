package pt.marazul.trip.infrastructure;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import pt.marazul.trip.domain.ReturnPolicy;

import static org.assertj.core.api.Assertions.assertThat;

class ReturnPolicyConfigurationTest {
    private final ApplicationContextRunner context = new ApplicationContextRunner()
            .withUserConfiguration(ReturnPolicyConfiguration.class);

    @Test
    void theRadiusAndTheContactComeFromTheConfiguration() {
        context.withPropertyValues(
                        "marazul.trip.returns.alternative-hub-radius-meters=1000",
                        "marazul.trip.returns.operator-contact=operacoes@marazul.test")
                .run(started -> {
                    ReturnPolicy policy = started.getBean(ReturnPolicy.class);
                    assertThat(policy.alternativeHubRadiusMeters()).isEqualTo(1000);
                    assertThat(policy.operatorContact()).isEqualTo("operacoes@marazul.test");
                });
    }

    @Test
    void anotherRadiusIsUsedWhenConfigured() {
        context.withPropertyValues(
                        "marazul.trip.returns.alternative-hub-radius-meters=500",
                        "marazul.trip.returns.operator-contact=operacoes@marazul.test")
                .run(started -> assertThat(started.getBean(ReturnPolicy.class).alternativeHubRadiusMeters()).isEqualTo(500));
    }

    @Test
    void theApplicationDoesNotStartWithoutTheOperatorContact() {
        context.withPropertyValues("marazul.trip.returns.alternative-hub-radius-meters=1000")
                .run(started -> assertThat(started).hasFailed());
    }

    @Test
    void theApplicationDoesNotStartWithAZeroRadius() {
        context.withPropertyValues(
                        "marazul.trip.returns.alternative-hub-radius-meters=0",
                        "marazul.trip.returns.operator-contact=operacoes@marazul.test")
                .run(started -> assertThat(started).hasFailed());
    }
}
