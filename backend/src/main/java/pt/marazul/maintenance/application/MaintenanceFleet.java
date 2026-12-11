package pt.marazul.maintenance.application;

import java.util.Optional;
import java.util.UUID;

public interface MaintenanceFleet {
    Optional<FleetVehicle> findByCode(String code);

    void takeOutOfService(UUID vehicleId);

    void returnToService(UUID vehicleId);
}
