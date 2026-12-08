package pt.marazul.gbfs.infrastructure;

import org.springframework.stereotype.Component;
import pt.marazul.booking.api.VehicleAvailabilityApi;
import pt.marazul.gbfs.application.NetworkStationsPort;
import pt.marazul.gbfs.domain.Station;
import pt.marazul.network.api.LocationView;
import pt.marazul.network.api.LocationsApi;

import java.util.List;

@Component
public class ModuleNetworkStationsAdapter implements NetworkStationsPort {
    private final LocationsApi locations;
    private final VehicleAvailabilityApi availability;

    public ModuleNetworkStationsAdapter(LocationsApi locations, VehicleAvailabilityApi availability) {
        this.locations = locations;
        this.availability = availability;
    }

    @Override
    public List<Station> stations() {
        return locations.network().stream()
                .filter(LocationView::acceptsReturns)
                .map(this::toStation)
                .toList();
    }

    private Station toStation(LocationView hub) {
        return new Station(hub.code(), hub.name(), hub.latitude(), hub.longitude(), hub.docks(), hub.freeDocks(),
                availability.reservableAt(hub.code()));
    }
}
