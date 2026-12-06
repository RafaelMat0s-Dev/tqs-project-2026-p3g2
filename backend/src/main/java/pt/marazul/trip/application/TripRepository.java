package pt.marazul.trip.application;

import pt.marazul.trip.domain.Trip;

import java.util.Optional;
import java.util.UUID;

public interface TripRepository {
    Trip save(Trip trip);

    Optional<Trip> findById(UUID id);

    Optional<Trip> findLatestByVehicleCode(String vehicleCode);
}
