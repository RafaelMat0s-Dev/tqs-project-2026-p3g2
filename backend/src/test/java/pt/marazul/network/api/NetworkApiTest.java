package pt.marazul.network.api;

import org.junit.jupiter.api.Test;
import pt.marazul.network.application.InMemoryLocations;
import pt.marazul.network.application.InMemorySegments;
import pt.marazul.network.application.LocationService;
import pt.marazul.network.application.SegmentService;
import pt.marazul.network.domain.ConsumptionRates;
import pt.marazul.network.domain.Location;
import pt.marazul.network.domain.Segment;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class NetworkApiTest {
    private static final String HOTEL = "hotel-alvina-mar";
    private static final String BEACH = "praia-da-ribeira";
    private static final String SAO_BRAS = "sao-bras";

    private final InMemorySegments segments = new InMemorySegments();
    private final LocationService locations = new LocationService(new InMemoryLocations(), Map::of);
    private final NetworkApi api = new ServiceNetworkApi(
            new SegmentService(segments, () -> new ConsumptionRates(150, 6)), locations);

    @Test
    void directSegmentGivesItsConsumptionInTenthsOfPp() {
        segments.save(new Segment(HOTEL, BEACH, 7000, 60, 10));

        assertThat(api.consumptionTenthsPp(HOTEL, BEACH)).contains(141);
    }

    @Test
    void onlyTheInverseSegmentExistsSoTheInverseConsumptionIsUsed() {
        segments.save(new Segment(HOTEL, BEACH, 7000, 60, 10));

        assertThat(api.consumptionTenthsPp(BEACH, HOTEL)).contains(111);
    }

    @Test
    void noSegmentInEitherDirectionGivesEmpty() {
        segments.save(new Segment(HOTEL, BEACH, 7000, 60, 10));

        assertThat(api.consumptionTenthsPp(HOTEL, SAO_BRAS)).isEmpty();
        assertThat(api.consumptionTenthsPp(SAO_BRAS, HOTEL)).isEmpty();
    }

    @Test
    void theDistanceOfASegmentIsTheSameInBothDirections() {
        segments.save(new Segment(HOTEL, BEACH, 7000, 60, 10));

        assertThat(api.distanceMeters(HOTEL, BEACH)).contains(7000);
        assertThat(api.distanceMeters(BEACH, HOTEL)).contains(7000);
    }

    @Test
    void noSegmentGivesNoDistance() {
        segments.save(new Segment(HOTEL, BEACH, 7000, 60, 10));

        assertThat(api.distanceMeters(HOTEL, SAO_BRAS)).isEmpty();
    }

    @Test
    void aHubIsReportedWithItsHub() {
        locations.register(Location.hub(HOTEL, "Hotel Alvina Mar", 32.65, -16.91, 20));

        assertThat(api.location(HOTEL)).contains(new NetworkLocation(HOTEL, "Hotel Alvina Mar", true));
    }

    @Test
    void aPointOfInterestIsReportedWithoutHub() {
        locations.register(Location.pointOfInterest("miradouro-costa-norte", "Miradouro da Costa Norte", 32.85, -17.02));

        assertThat(api.location("miradouro-costa-norte"))
                .contains(new NetworkLocation("miradouro-costa-norte", "Miradouro da Costa Norte", false));
    }

    @Test
    void anUnknownLocationIsEmpty() {
        assertThat(api.location("sitio-desconhecido")).isEmpty();
    }

    @Test
    void aHubLockedForAReturnReportsItsFreeDocks() {
        locations.register(Location.hub(HOTEL, "Hotel Alvina Mar", 32.65, -16.91, 20));

        assertThat(api.lockForReturn(HOTEL)).contains(new HubOccupancy(HOTEL, "Hotel Alvina Mar", true, 20));
        assertThat(api.lockForReturn(SAO_BRAS)).isEmpty();
    }

    @Test
    void aPointOfInterestLockedForAReturnHasNoFreeDocks() {
        locations.register(Location.pointOfInterest("miradouro", "Miradouro da Costa Norte", 32.85, -17.02));

        assertThat(api.lockForReturn("miradouro")).contains(new HubOccupancy("miradouro", "Miradouro da Costa Norte",
                false, 0));
    }

    @Test
    void theNearestHubWithFreeDocksIsProposedWithItsDistance() {
        locations.register(Location.hub(BEACH, "Praia da Ribeira", 37.0861, -8.2562, 12));
        locations.register(Location.hub(SAO_BRAS, "São Brás", 37.09195, -8.2562, 12));

        assertThat(api.nearestHubWithFreeDocks(BEACH, 1000)).contains(new NearbyHub(SAO_BRAS, "São Brás", 650));
    }
}
