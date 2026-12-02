package pt.marazul.network.infrastructure;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import pt.marazul.fleet.api.FleetApi;
import pt.marazul.fleet.api.VehicleView;
import pt.marazul.network.application.ParkedVehiclesPort;
import pt.marazul.support.TestcontainersConfiguration;

import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class FleetParkedVehiclesAdapterIT {
    @Autowired
    ParkedVehiclesPort parkedVehicles;

    @Autowired
    FleetApi fleet;

    private final String hub = "hotel-alvina-mar-" + UUID.randomUUID().toString().substring(0, 8);

    private VehicleView registerAtHub() {
        for (int attempt = 0; attempt < 50; attempt++) {
            String code = "B-" + ThreadLocalRandom.current().nextInt(100, 1000);
            if (fleet.findByCode(code).isEmpty()) {
                return fleet.register(code, "E_BIKE", hub);
            }
        }
        throw new IllegalStateException("sem código B-xx livre");
    }

    @Test
    void aHubWithoutVehiclesDoesNotAppear() {
        assertThat(parkedVehicles.parkedByHub()).doesNotContainKey(hub);
    }

    @Test
    void theVehiclesParkedAtAHubAreCounted() {
        registerAtHub();
        fleet.activate(registerAtHub().id());

        assertThat(parkedVehicles.parkedByHub()).containsEntry(hub, 2);
    }

    @Test
    void retiredVehiclesDoNotTakeADock() {
        registerAtHub();
        fleet.retire(registerAtHub().id());

        assertThat(parkedVehicles.parkedByHub()).containsEntry(hub, 1);
    }

    @Test
    void vehiclesInUseAreNotAtTheHub() {
        registerAtHub();
        VehicleView riding = fleet.activate(registerAtHub().id());
        fleet.markReserved(riding.id());
        fleet.startTrip(riding.id());

        assertThat(parkedVehicles.parkedByHub()).containsEntry(hub, 1);
    }
}
