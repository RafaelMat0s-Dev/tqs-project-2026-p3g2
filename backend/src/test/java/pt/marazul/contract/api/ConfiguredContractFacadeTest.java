package pt.marazul.contract.api;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class ConfiguredContractFacadeTest {
    private final ConfiguredContractFacade facade = new ConfiguredContractFacade(Duration.ofMinutes(15), 16, 18);

    @Test
    void exposesTheConfiguredPickupWindow() {
        assertThat(facade.pickupWindow()).isEqualTo(Duration.ofMinutes(15));
    }

    @Test
    void exposesTheConfiguredAgeRules() {
        assertThat(facade.ageRules()).isEqualTo(new AgeRules(16, 18));
        assertThat(new ConfiguredContractFacade(Duration.ofMinutes(15), 15, 21).ageRules())
                .isEqualTo(new AgeRules(15, 21));
    }
}
