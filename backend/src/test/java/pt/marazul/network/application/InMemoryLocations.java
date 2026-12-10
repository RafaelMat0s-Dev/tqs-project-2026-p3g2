package pt.marazul.network.application;

import pt.marazul.network.domain.Location;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class InMemoryLocations implements LocationRepository {
    private final List<Location> locations = new ArrayList<>();
    private final List<String> locked = new ArrayList<>();

    @Override
    public synchronized boolean exists(String code) {
        return findByCode(code).isPresent();
    }

    @Override
    public synchronized Optional<Location> findByCode(String code) {
        return locations.stream().filter(location -> location.code().equals(code)).findFirst();
    }

    @Override
    public synchronized Optional<Location> lockByCode(String code) {
        locked.add(code);
        return findByCode(code);
    }

    public synchronized List<String> locked() {
        return List.copyOf(locked);
    }

    @Override
    public synchronized void save(Location location) {
        locations.add(location);
    }

    @Override
    public synchronized void update(Location location) {
        locations.replaceAll(existing -> existing.code().equals(location.code()) ? location : existing);
    }

    @Override
    public synchronized List<Location> findAll() {
        return List.copyOf(locations);
    }
}
