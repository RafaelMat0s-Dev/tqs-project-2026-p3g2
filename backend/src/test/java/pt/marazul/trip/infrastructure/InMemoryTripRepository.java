package pt.marazul.trip.infrastructure;

import pt.marazul.trip.application.TripRepository;
import pt.marazul.trip.domain.Trip;

import java.util.Comparator;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class InMemoryTripRepository implements TripRepository {
    private final Map<UUID, Trip> trips = new ConcurrentHashMap<>();

    @Override
    public Trip save(Trip trip) {
        trips.put(trip.id(), trip);
        return trip;
    }

    @Override
    public Optional<Trip> findById(UUID id) {
        return Optional.ofNullable(trips.get(id));
    }

    @Override
    public Optional<Trip> findLatestByVehicleCode(String vehicleCode) {
        return trips.values().stream()
                .filter(trip -> trip.vehicleCode().equals(vehicleCode))
                .max(Comparator.comparing(Trip::startedAt));
    }
}
