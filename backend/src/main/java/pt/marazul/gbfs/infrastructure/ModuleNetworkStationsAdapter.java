package pt.marazul.gbfs.infrastructure;

import org.springframework.stereotype.Component;
import pt.marazul.booking.api.VehicleAvailabilityApi;
import pt.marazul.gbfs.application.NetworkStationsPort;
import pt.marazul.gbfs.domain.Station;
import pt.marazul.network.api.LocationView;
import pt.marazul.network.api.NetworkApi;

import java.util.List;

@Component
public class ModuleNetworkStationsAdapter implements NetworkStationsPort {
    private final NetworkApi network;
    private final VehicleAvailabilityApi availability;

    public ModuleNetworkStationsAdapter(NetworkApi network, VehicleAvailabilityApi availability) {
        this.network = network;
        this.availability = availability;
    }

    @Override
    public List<Station> stations() {
        return network.network().stream()
                .filter(LocationView::acceptsReturns)
                .map(this::toStation)
                .toList();
    }

    private Station toStation(LocationView hub) {
        return new Station(hub.code(), hub.name(), hub.latitude(), hub.longitude(), hub.docks(), hub.freeDocks(),
                availability.reservableAt(hub.code()));
    }
}
