package pt.marazul.network.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import pt.marazul.network.domain.AlternativeHubs;
import pt.marazul.network.domain.Location;
import pt.marazul.shared.domain.BusinessRuleConflict;

import java.util.HashMap;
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

    public boolean registerOrUpdate(Location location) {
        Optional<Location> existing = locations.findByCode(location.code());
        if (existing.isEmpty()) {
            register(location);
            return true;
        }
        if (existing.get().equals(location)) {
            return false;
        }
        locations.update(location);
        return true;
    }

    @Transactional
    public LocationAvailability updateCapacity(String code, int docks) {
        Location current = locations.lockByCode(code).orElseThrow(() -> new LocationNotFound(code));
        int parked = parkedVehicles.parkedByHub().getOrDefault(code, 0);
        Location updated = current.withDocks(docks, parked);
        locations.update(updated);
        return new LocationAvailability(updated, updated.freeDocks(parked));
    }

    public Optional<Location> find(String code) {
        return locations.findByCode(code);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<LocationAvailability> lockForReturn(String code) {
        return locations.lockByCode(code).map(location -> new LocationAvailability(location, location.acceptsReturns()
                ? location.freeDocks(parkedVehicles.parkedByHub().getOrDefault(location.code(), 0))
                : null));
    }

    public Optional<AlternativeHubs.AlternativeHub> nearestWithFreeDocks(String code, long radiusMeters) {
        return locations.findByCode(code).flatMap(full -> {
            Map<Location, Integer> freeDocks = new HashMap<>();
            network().stream().filter(LocationAvailability::acceptsReturns)
                    .forEach(availability -> freeDocks.put(availability.location(), availability.freeDocks()));
            return AlternativeHubs.nearestWithFreeDocks(full, freeDocks, radiusMeters);
        });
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
