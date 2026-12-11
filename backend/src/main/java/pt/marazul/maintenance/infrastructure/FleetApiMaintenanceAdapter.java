package pt.marazul.maintenance.infrastructure;

import org.springframework.stereotype.Component;
import pt.marazul.fleet.api.FleetApi;
import pt.marazul.maintenance.application.FleetVehicle;
import pt.marazul.maintenance.application.MaintenanceFleet;

import java.util.Optional;
import java.util.UUID;

@Component
class FleetApiMaintenanceAdapter implements MaintenanceFleet {
    private final FleetApi fleetApi;

    FleetApiMaintenanceAdapter(FleetApi fleetApi) {
        this.fleetApi = fleetApi;
    }

    @Override
    public Optional<FleetVehicle> findByCode(String code) {
        return fleetApi.findByCode(code).map(view -> new FleetVehicle(view.id(), view.code()));
    }

    @Override
    public void takeOutOfService(UUID vehicleId) {
        fleetApi.takeOutOfService(vehicleId);
    }

    @Override
    public void returnToService(UUID vehicleId) {
        fleetApi.returnFromMaintenance(vehicleId);
    }
}
