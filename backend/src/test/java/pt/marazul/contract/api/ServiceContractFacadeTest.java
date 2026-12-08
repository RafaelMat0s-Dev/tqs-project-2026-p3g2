package pt.marazul.contract.api;

import org.junit.jupiter.api.Test;
import pt.marazul.contract.application.ContractMetrics;
import pt.marazul.contract.application.ContractService;
import pt.marazul.support.ContractFixtures;
import pt.marazul.support.InMemoryContractVersionRepository;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class ServiceContractFacadeTest {
    private static final Instant NOW = Instant.parse("2026-12-01T09:00:00Z");
    private static final Instant V2_FROM = Instant.parse("2026-12-15T00:00:00Z");

    private final InMemoryContractVersionRepository repository = new InMemoryContractVersionRepository();

    private ContractFacade facadeAt(Instant instant) {
        return new ServiceContractFacade(new ContractService(repository, Clock.fixed(instant, ZoneOffset.UTC), mock(ContractMetrics.class)));
    }

    @Test
    void theAgeRulesComeFromVersion1() {
        assertThat(facadeAt(NOW).ageRules()).isEqualTo(new AgeRules(16, 18));
    }

    @Test
    void theAgeRulesFollowTheVersionInForce() {
        new ContractService(repository, Clock.fixed(NOW, ZoneOffset.UTC), mock(ContractMetrics.class))
                .publish(ContractFixtures.terms().minimumAge(17).adultAge(21).build(), V2_FROM);

        assertThat(facadeAt(V2_FROM.minusNanos(1)).ageRules()).isEqualTo(new AgeRules(16, 18));
        assertThat(facadeAt(V2_FROM).ageRules()).isEqualTo(new AgeRules(17, 21));
    }

    @Test
    void thePickupWindowComesFromTheVersionInForce() {
        assertThat(facadeAt(NOW).pickupWindow()).isEqualTo(Duration.ofMinutes(15));
        assertThat(facadeAt(NOW).current().maxDuration()).isEqualTo(Duration.ofMinutes(240));
    }
}
