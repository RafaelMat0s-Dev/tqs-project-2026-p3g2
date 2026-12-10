package pt.marazul.network.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;
import pt.marazul.network.application.ConsumptionRatesPort;
import pt.marazul.network.application.InMemoryLocations;
import pt.marazul.network.application.InMemorySegments;
import pt.marazul.network.application.LocationService;
import pt.marazul.network.application.SegmentService;
import pt.marazul.network.domain.ConsumptionRates;
import pt.marazul.network.domain.Location;
import pt.marazul.network.domain.LocationKind;
import pt.marazul.network.domain.Segment;

class DemoNetworkSeederTest {
    private static final ConsumptionRatesPort RATES = () -> new ConsumptionRates(150, 6);

    private final InMemorySegments segmentRepository = new InMemorySegments();
    private final LocationService locations = new LocationService(new InMemoryLocations(), Map::of);
    private final SegmentService segments = new SegmentService(segmentRepository, RATES);
    private final DemoNetworkSeeder seeder = new DemoNetworkSeeder(locations, segments);

    @Test
    void theDemonstrationNetworkHasThreeHubsAndAViewpoint() {
        seeder.seed();

        assertThat(locations.find("hotel-alvina-mar")).map(Location::kind).contains(LocationKind.HUB);
        assertThat(locations.find("praia-da-ribeira")).map(Location::kind).contains(LocationKind.HUB);
        assertThat(locations.find("sao-bras")).map(Location::kind).contains(LocationKind.HUB);
        assertThat(locations.find("miradouro-costa-norte")).map(Location::kind)
                .contains(LocationKind.POINT_OF_INTEREST);
    }

    @Test
    void theViewpointSegmentHasNoRouteFromSaoBras() {
        seeder.seed();

        assertThat(segmentRepository.findAll()).containsExactlyInAnyOrder(
                new Segment("hotel-alvina-mar", "praia-da-ribeira", 7000, 60, 10),
                new Segment("hotel-alvina-mar", "miradouro-costa-norte", 6200, 410, 0));
    }

    @Test
    void theReturnFromTheViewpointCosts9Point3Pp() {
        seeder.seed();

        Segment inverse = segments.find("miradouro-costa-norte", "hotel-alvina-mar");

        assertThat(segments.consumptionPp(inverse)).isEqualByComparingTo("9.3");
    }

    @Test
    void seedingTwiceCreatesNothingTheSecondTime() {
        assertThat(seeder.seed()).isEqualTo(6);
        assertThat(seeder.seed()).isZero();
        assertThat(locations.network()).hasSize(4);
        assertThat(segmentRepository.findAll()).hasSize(2);
    }

    @Test
    void aDemoLocationFromAnOlderSeedIsUpdatedToTheCurrentCoordinatesAndDocks() {
        locations.register(Location.hub("sao-bras", "São Brás", 37.0611, -8.2562, 8));

        assertThat(seeder.seed()).isEqualTo(6);

        Location saoBras = locations.find("sao-bras").orElseThrow();
        assertThat(saoBras).isEqualTo(Location.hub("sao-bras", "São Brás", 37.09195, -8.2562, 20));
        assertThat(locations.find("praia-da-ribeira").orElseThrow().distanceMetersTo(saoBras)).isEqualTo(650);
        assertThat(seeder.seed()).isZero();
    }
}
