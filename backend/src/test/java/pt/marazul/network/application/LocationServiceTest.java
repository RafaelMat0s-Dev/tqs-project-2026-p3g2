package pt.marazul.network.application;

import org.junit.jupiter.api.Test;
import pt.marazul.network.domain.Location;
import pt.marazul.shared.domain.BusinessRuleConflict;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LocationServiceTest {
    private static final Location HOTEL =
            Location.hub("hotel-alvina-mar", "Hotel Alvina Mar", 32.65, -16.91, 12);
    private static final Location VIEWPOINT =
            Location.pointOfInterest("miradouro-da-costa-norte", "Miradouro da Costa Norte", 32.85, -17.02);

    private final InMemoryLocations locations = new InMemoryLocations();
    private final Map<String, Integer> parked = new HashMap<>();
    private final LocationService service = new LocationService(locations, () -> Map.copyOf(parked));

    @Test
    void aRegisteredHubIsFoundByItsCode() {
        service.register(HOTEL);

        assertThat(service.find(HOTEL.code())).contains(HOTEL);
    }

    @Test
    void anUnknownCodeIsNotFound() {
        assertThat(service.find("praia-da-ribeira")).isEmpty();
    }

    @Test
    void theSameCodeIsNotRegisteredTwice() {
        service.register(HOTEL);

        assertThatThrownBy(() -> service.register(HOTEL))
                .isInstanceOfSatisfying(BusinessRuleConflict.class,
                        error -> assertThat(error.rule()).isEqualTo(LocationService.LOCATION_EXISTS));
        assertThat(locations.findAll()).hasSize(1);
    }

    @Test
    void aPointOfInterestCannotReuseTheCodeOfAHub() {
        service.register(HOTEL);

        assertThatThrownBy(() -> service.register(
                Location.pointOfInterest(HOTEL.code(), "Outro nome", 32.85, -17.02)))
                .isInstanceOf(BusinessRuleConflict.class);
    }

    @Test
    void theNetworkShowsTheFreeDocksOfEachHub() {
        service.register(HOTEL);
        parked.put(HOTEL.code(), 5);

        assertThat(service.network()).containsExactly(new LocationAvailability(HOTEL, 7));
    }

    @Test
    void aHubWithoutVehiclesHasAllDocksFree() {
        service.register(HOTEL);

        assertThat(service.network()).containsExactly(new LocationAvailability(HOTEL, 12));
    }

    @Test
    void aPointOfInterestAppearsWithoutFreeDocks() {
        service.register(HOTEL);
        service.register(VIEWPOINT);

        assertThat(service.network()).containsExactly(
                new LocationAvailability(HOTEL, 12), new LocationAvailability(VIEWPOINT, null));
    }

    @Test
    void vehiclesAtAnUnknownHubDoNotChangeTheNetwork() {
        service.register(HOTEL);
        parked.put("hub-que-nao-existe", 3);

        assertThat(service.network()).containsExactly(new LocationAvailability(HOTEL, 12));
    }

    @Test
    void anAvailabilityKnowsWhetherTheLocationAcceptsReturns() {
        assertThat(new LocationAvailability(HOTEL, 12).acceptsReturns()).isTrue();
        assertThat(new LocationAvailability(VIEWPOINT, null).acceptsReturns()).isFalse();
    }
}
