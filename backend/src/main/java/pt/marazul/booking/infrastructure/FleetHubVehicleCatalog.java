package pt.marazul.booking.infrastructure;

import org.springframework.stereotype.Component;
import pt.marazul.booking.application.HubVehicleCatalog;
import pt.marazul.booking.domain.HubVehicle;
import pt.marazul.booking.domain.Vehicle;
import pt.marazul.fleet.api.FleetApi;
import pt.marazul.fleet.api.VehicleView;

import java.util.List;
import java.util.Optional;

@Component
public class FleetHubVehicleCatalog implements HubVehicleCatalog {
    private final FleetApi fleet;

    public FleetHubVehicleCatalog(FleetApi fleet) {
        this.fleet = fleet;
    }

    @Override
    public List<HubVehicle> availableAt(String hubId) {
        return fleet.list(Optional.of(VehicleView.Status.AVAILABLE), Optional.of(hubId)).stream()
                .map(FleetHubVehicleCatalog::toHubVehicle)
                .toList();
    }

    private static HubVehicle toHubVehicle(VehicleView vehicle) {
        int battery = vehicle.batteryPercentage() == null ? 0 : vehicle.batteryPercentage();
        return new HubVehicle(vehicle.id(), vehicle.code(), vehicle.baseHubCode(), vehicle.type(), battery,
                Vehicle.Status.valueOf(vehicle.status().name()));
    }
}
