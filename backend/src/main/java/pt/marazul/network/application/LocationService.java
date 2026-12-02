package pt.marazul.network.application;

import org.springframework.stereotype.Service;
import pt.marazul.network.domain.Location;
import pt.marazul.shared.domain.BusinessRuleConflict;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class LocationService {
    public static final String LOCATION_EXISTS = "LOCATION_EXISTS";

    private final LocationRepository locations;
    private final ParkedVehiclesPort parkedVehicles;

    public LocationService(LocationRepository locations, ParkedVehiclesPort parkedVehicles) {
        this.locations = locations;
        this.parkedVehicles = parkedVehicles;
    }

    public Location register(Location location) {
        if (locations.exists(location.code())) {
            throw new BusinessRuleConflict(LOCATION_EXISTS, "Já existe um local com o código " + location.code() + ".");
        }
        locations.save(location);
        return location;
    }

    public Optional<Location> find(String code) {
        return locations.findByCode(code);
    }

    public List<LocationAvailability> network() {
        Map<String, Integer> parked = parkedVehicles.parkedByHub();
        return locations.findAll().stream()
                .map(location -> new LocationAvailability(location, location.acceptsReturns()
                        ? location.freeDocks(parked.getOrDefault(location.code(), 0))
                        : null))
                .toList();
    }
}
