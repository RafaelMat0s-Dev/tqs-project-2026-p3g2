package pt.marazul.network.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import pt.marazul.network.application.LocationAvailability;
import pt.marazul.network.application.LocationService;
import pt.marazul.network.domain.Location;
import pt.marazul.support.TestcontainersConfiguration;

@SpringBootTest(properties = "marazul.demo.enabled=true")
@Import(TestcontainersConfiguration.class)
class DemoNetworkSeederIT {
    @Autowired LocationService locations;
    @Autowired DemoNetworkSeeder seeder;
    @Autowired JdbcTemplate jdbc;

    @Test
    void aDemoDatabaseSeededWithTheOldSaoBrasIsCorrectedSoTheBeachProposesSaoBrasAt650Metres() {
        jdbc.update("UPDATE network_location SET latitude = 37.0611, longitude = -8.2562, docks = 8 WHERE code = 'sao-bras'");

        assertThat(seeder.seed()).isEqualTo(1);

        Location saoBras = locations.find("sao-bras").orElseThrow();
        assertThat(saoBras.latitude()).isEqualTo(37.09195);
        assertThat(saoBras.docks()).isEqualTo(20);
        assertThat(locations.find("praia-da-ribeira").orElseThrow().distanceMetersTo(saoBras)).isEqualTo(650);
        assertThat(seeder.seed()).isZero();
    }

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
