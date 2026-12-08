package pt.marazul.network.infrastructure;

import org.springframework.stereotype.Component;
import pt.marazul.fleet.api.FleetApi;
import pt.marazul.fleet.api.VehicleView;
import pt.marazul.network.application.ParkedVehiclesPort;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class FleetParkedVehiclesAdapter implements ParkedVehiclesPort {
    private static final Set<VehicleView.Status> AWAY_FROM_THE_HUB =
            Set.of(VehicleView.Status.IN_USE, VehicleView.Status.RETIRED);

    private final FleetApi fleet;

    public FleetParkedVehiclesAdapter(FleetApi fleet) {
        this.fleet = fleet;
    }

    @Override
    public Map<String, Integer> parkedByHub() {
        return fleet.list(Optional.empty(), Optional.empty()).stream()
                .filter(vehicle -> !AWAY_FROM_THE_HUB.contains(vehicle.status()))
                .collect(Collectors.groupingBy(VehicleView::baseHubCode, Collectors.summingInt(vehicle -> 1)));
    }
}
