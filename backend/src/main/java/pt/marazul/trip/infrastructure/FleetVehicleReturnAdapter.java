package pt.marazul.trip.infrastructure;

import org.springframework.stereotype.Component;
import pt.marazul.fleet.api.FleetApi;
import pt.marazul.trip.application.VehicleReturnPort;

import java.util.UUID;

@Component
class FleetVehicleReturnAdapter implements VehicleReturnPort {
    private final FleetApi fleet;

    FleetVehicleReturnAdapter(FleetApi fleet) {
        this.fleet = fleet;
    }

    @Override
    public void parkAt(UUID vehicleId, String hubCode) {
        fleet.endTripAt(vehicleId, hubCode);
    }

    @Override
    public void endTripInPlace(UUID vehicleId) {
        fleet.endTrip(vehicleId);
    }
}
