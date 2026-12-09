package pt.marazul.network.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import org.junit.jupiter.api.Test;
import pt.marazul.network.application.ConsumptionRatesPort;
import pt.marazul.network.application.InMemoryLocations;
import pt.marazul.network.application.InMemorySegments;
import pt.marazul.network.application.LocationService;
import pt.marazul.network.application.ParkedVehiclesPort;
import pt.marazul.network.application.SegmentService;
import pt.marazul.network.domain.Location;
import pt.marazul.network.domain.LocationKind;

class DemoNetworkSeederTest {
    private final InMemoryLocations locations = new InMemoryLocations();
    private final InMemorySegments segments = new InMemorySegments();
    private final DemoNetworkSeeder seeder = new DemoNetworkSeeder(
            new LocationService(locations, mock(ParkedVehiclesPort.class)),
            new SegmentService(segments, mock(ConsumptionRatesPort.class)));

    @Test
    void seedingRegistersTheThreeHubsAndTheSegment() {
        assertThat(seeder.seed()).isEqualTo(4);
        assertThat(locations.findAll()).extracting(Location::code)
                .containsExactlyInAnyOrder("hotel-alvina-mar", "praia-da-ribeira", "sao-bras");
        assertThat(locations.findAll()).extracting(Location::kind).containsOnly(LocationKind.HUB);
        assertThat(segments.findAll()).hasSize(1);
    }

    @Test
    void seedingTwiceRegistersEverythingOnce() {
        seeder.seed();
        assertThat(seeder.seed()).isZero();
        assertThat(locations.findAll()).hasSize(3);
        assertThat(segments.findAll()).hasSize(1);
    }
}
