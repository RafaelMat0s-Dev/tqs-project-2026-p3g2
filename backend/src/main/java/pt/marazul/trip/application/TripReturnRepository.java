package pt.marazul.trip.application;

import pt.marazul.trip.domain.TripReturn;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public interface TripReturnRepository {
    boolean existsFor(UUID tripId);

    Optional<TripReturn> findByTripId(UUID tripId);

    Map<UUID, TripReturn> findByTripIds(Collection<UUID> tripIds);

    void save(TripReturn tripReturn);
}
