package pt.marazul.booking.application;

import org.springframework.stereotype.Service;
import pt.marazul.booking.domain.HubVehicle;
import pt.marazul.booking.domain.VehicleSearch;

import java.util.List;
import java.util.Optional;

@Service
public class VehicleSearchService {
    private final HubVehicleCatalog catalog;
    private final MinimumBatteryPort minimumBattery;
    private final DestinationEligibilityPort destinations;

    public VehicleSearchService(HubVehicleCatalog catalog, MinimumBatteryPort minimumBattery,
                               DestinationEligibilityPort destinations) {
        this.catalog = catalog;
        this.minimumBattery = minimumBattery;
        this.destinations = destinations;
    }

    public List<HubVehicle> search(String hubId, Optional<String> type, Optional<String> destination) {
        return VehicleSearch.reservable(catalog.availableAt(hubId), type, minimumBattery.minimumBatteryPercentage());
    }
}
