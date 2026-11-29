package pt.marazul.fleet.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Import;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;
import pt.marazul.MarAzulApplication;
import pt.marazul.fleet.api.FleetApi;
import pt.marazul.fleet.api.VehicleView;
import pt.marazul.support.MosquittoContainers;
import pt.marazul.support.TestcontainersConfiguration;

@SpringBootTest(properties = "marazul.demo.enabled=true")
@Import(TestcontainersConfiguration.class)
class DemoFleetSeederIT {
    @Autowired FleetApi fleet;
    @Autowired DemoFleetSeeder seeder;
    @Autowired PostgreSQLContainer postgres;
    @Autowired GenericContainer<?> mosquittoContainer;

    private List<VehicleView> all(FleetApi api) {
        return api.list(Optional.empty(), Optional.empty());
    }

    private static Set<UUID> ids(List<VehicleView> vehicles) {
        return vehicles.stream().map(VehicleView::id).collect(Collectors.toSet());
    }

    @Test
    void theApplicationStartsWithSixtyAvailableVehiclesFromB01ToB60() {
        List<VehicleView> vehicles = all(fleet);

        assertThat(vehicles).hasSize(60).allSatisfy(vehicle ->
                assertThat(vehicle.status()).isEqualTo(VehicleView.Status.AVAILABLE));
        assertThat(vehicles).extracting(VehicleView::code).containsExactlyInAnyOrderElementsOf(
                IntStream.rangeClosed(1, 60).mapToObj(n -> "B-%02d".formatted(n)).toList());
        assertThat(fleet.findByCode("B-03")).map(VehicleView::baseHubCode).contains("hotel-alvina-mar");
        assertThat(fleet.findByCode("B-57")).map(VehicleView::type).contains("CARGO");
    }

    @ParameterizedTest
    @ValueSource(strings = {"hotel-alvina-mar", "praia-da-ribeira", "sao-bras", "hub-4", "hub-5", "hub-6"})
    void eachOfTheSixSimulatorHubsHasTenVehicles(String hub) {
        assertThat(fleet.list(Optional.empty(), Optional.of(hub))).hasSize(10);
    }

    @Test
    void runningTheSeederAgainDoesNotDuplicate() {
        Set<UUID> before = ids(all(fleet));

        assertThat(seeder.seed()).isZero();

        assertThat(ids(all(fleet))).isEqualTo(before).hasSize(60);
    }

    @Test
    void aSecondStartupOnTheSameDatabaseDoesNotDuplicate() {
        Set<UUID> before = ids(all(fleet));

        try (ConfigurableApplicationContext second = new SpringApplicationBuilder(MarAzulApplication.class)
                .properties(
                        "server.port=0",
                        "marazul.demo.enabled=true",
                        "spring.datasource.url=" + postgres.getJdbcUrl(),
                        "spring.datasource.username=" + postgres.getUsername(),
                        "spring.datasource.password=" + postgres.getPassword(),
                        "marazul.telemetry.broker-url=" + MosquittoContainers.brokerUrl(mosquittoContainer))
                .run()) {
            assertThat(ids(all(second.getBean(FleetApi.class)))).isEqualTo(before).hasSize(60);
        }
    }
}
