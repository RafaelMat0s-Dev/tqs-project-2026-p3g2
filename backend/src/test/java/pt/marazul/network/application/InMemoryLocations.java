package pt.marazul.network.application;

import pt.marazul.network.domain.Location;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class InMemoryLocations implements LocationRepository {
    private final List<Location> locations = new ArrayList<>();

    @Override
    public synchronized boolean exists(String code) {
        return findByCode(code).isPresent();
    }

    @Override
    public synchronized Optional<Location> findByCode(String code) {
        return locations.stream().filter(location -> location.code().equals(code)).findFirst();
    }

    @Override
    public synchronized void save(Location location) {
        locations.add(location);
    }

    @Override
    public synchronized List<Location> findAll() {
        return List.copyOf(locations);
    }
}
