package pt.marazul.support;

import pt.marazul.fleet.api.FleetApi;
import pt.marazul.network.application.LocationService;
import pt.marazul.network.domain.Location;

import java.util.concurrent.ThreadLocalRandom;

public final class ReturnNetwork {
    private static final double METERS_PER_DEGREE_OF_LATITUDE = 111_194.93;

    private final LocationService locations;
    private final FleetApi fleet;
    private final double latitude;
    private final double longitude;

    public ReturnNetwork(LocationService locations, FleetApi fleet) {
        this.locations = locations;
        this.fleet = fleet;
        this.latitude = ThreadLocalRandom.current().nextDouble(-60, 60);
        this.longitude = ThreadLocalRandom.current().nextDouble(-170, 170);
    }

    public String hub(String name, int docks, int parkedBikes) {
        return hubNorthOf(name, docks, parkedBikes, 0);
    }

    public String hubNorthOf(String name, int docks, int parkedBikes, long metersNorth) {
        String code = HubFixtures.uniqueHub(name);
        locations.register(Location.hub(code, name, latitude + metersNorth / METERS_PER_DEGREE_OF_LATITUDE, longitude,
                docks));
        for (int bike = 0; bike < parkedBikes; bike++) {
            HubFixtures.registerActive(fleet, code, "E_BIKE");
        }
        return code;
    }
}
