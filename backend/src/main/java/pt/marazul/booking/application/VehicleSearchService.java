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

    public VehicleSearchService(HubVehicleCatalog catalog, MinimumBatteryPort minimumBattery) {
        this.catalog = catalog;
        this.minimumBattery = minimumBattery;
    }

    public List<HubVehicle> search(String hubId, Optional<String> type) {
        return VehicleSearch.reservable(catalog.availableAt(hubId), type, minimumBattery.minimumBatteryPercentage());
    }
}
