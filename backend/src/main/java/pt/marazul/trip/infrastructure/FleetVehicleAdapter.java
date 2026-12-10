package pt.marazul.trip.infrastructure;

import org.springframework.stereotype.Component;
import pt.marazul.fleet.api.FleetApi;
import pt.marazul.trip.application.FleetVehiclePort;

import java.util.Optional;
import java.util.UUID;

@Component
class FleetVehicleAdapter implements FleetVehiclePort {
    private final FleetApi fleet;

    FleetVehicleAdapter(FleetApi fleet) {
        this.fleet = fleet;
    }

    @Override
    public Optional<TripVehicle> find(UUID vehicleId) {
        return fleet.findById(vehicleId).map(vehicle -> new TripVehicle(vehicle.code(), vehicle.baseHubCode()));
    }
}
