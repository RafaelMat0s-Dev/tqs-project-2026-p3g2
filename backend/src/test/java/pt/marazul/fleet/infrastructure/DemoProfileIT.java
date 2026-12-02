package pt.marazul.fleet.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import pt.marazul.fleet.api.FleetApi;
import pt.marazul.identity.infrastructure.DemoGuestsLoader;
import pt.marazul.support.TestcontainersConfiguration;

@SpringBootTest
@ActiveProfiles("demo")
@Import(TestcontainersConfiguration.class)
class DemoProfileIT {
    @Autowired ApplicationContext context;
    @Autowired FleetApi fleet;

    @Test
    void theDemoProfileAloneLoadsTheDemoGuestsAndTheDemoFleet() {
        assertThat(context.getBeansOfType(DemoGuestsLoader.class)).hasSize(1);
        assertThat(context.getBeansOfType(DemoFleetSeeder.class)).hasSize(1);
        assertThat(fleet.list(Optional.empty(), Optional.empty())).hasSize(60);
    }
}
