package pt.marazul.trip.application;

import java.util.Optional;
import java.util.UUID;

public interface FleetVehiclePort {
    Optional<TripVehicle> find(UUID vehicleId);

    record TripVehicle(String code, String baseHubCode) { }
}
