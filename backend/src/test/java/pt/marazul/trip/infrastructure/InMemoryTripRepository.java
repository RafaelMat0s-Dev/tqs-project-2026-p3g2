package pt.marazul.trip.infrastructure;

import pt.marazul.trip.application.TripRepository;
import pt.marazul.trip.domain.ReturnWarning;
import pt.marazul.trip.domain.Trip;

import java.util.Comparator;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

public class InMemoryTripRepository implements TripRepository {
    private final Map<UUID, Trip> trips;

    public InMemoryTripRepository() {
        this.trips = new ConcurrentHashMap<>();
    }

    public InMemoryTripRepository(InMemoryTripRepository sharing) {
        this.trips = sharing.trips;
    }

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
    public Optional<Trip> findLatestAwaitingReturnWarning(String vehicleCode) {
        return trips.values().stream()
                .filter(trip -> trip.vehicleCode().equals(vehicleCode))
                .filter(Trip::awaitsReturnWarning)
                .max(Comparator.comparing(Trip::startedAt));
    }

    @Override
    public boolean recordReturnWarning(UUID tripId, ReturnWarning warning) {
        AtomicBoolean recorded = new AtomicBoolean();
        trips.computeIfPresent(tripId, (id, trip) -> {
            if (trip.hasReturnWarning()) {
                return trip;
            }
            recorded.set(true);
            return trip.withReturnWarning(warning);
        });
        return recorded.get();
    }
}
