package pt.marazul.network.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import pt.marazul.network.application.LocationAvailability;
import pt.marazul.network.application.LocationService;
import pt.marazul.support.TestcontainersConfiguration;

@SpringBootTest(properties = "marazul.demo.enabled=true")
@Import(TestcontainersConfiguration.class)
class DemoNetworkSeederIT {
    @Autowired LocationService locations;
    @Autowired DemoNetworkSeeder seeder;

    @Test
    void theDemoNetworkHasTheThreeHubsWithFreeDocksAndSeedingAgainChangesNothing() {
        assertThat(locations.network()).extracting(item -> item.location().code())
                .contains("hotel-alvina-mar", "praia-da-ribeira", "sao-bras");
        assertThat(locations.network()).filteredOn(item -> item.location().code().equals("sao-bras"))
                .extracting(LocationAvailability::freeDocks).isNotEmpty().doesNotContainNull();

        int before = locations.network().size();
        assertThat(seeder.seed()).isZero();
        assertThat(locations.network()).hasSize(before);
    }
}
