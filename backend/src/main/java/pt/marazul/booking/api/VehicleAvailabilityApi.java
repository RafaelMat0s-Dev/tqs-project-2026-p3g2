package pt.marazul.booking.api;

import org.springframework.stereotype.Component;
import pt.marazul.booking.application.VehicleSearchService;

import java.util.Optional;

@Component
public class VehicleAvailabilityApi {
    private final VehicleSearchService search;

    public VehicleAvailabilityApi(VehicleSearchService search) {
        this.search = search;
    }

    public int reservableAt(String hubCode) {
        return search.search(hubCode, Optional.empty(), Optional.empty()).size();
    }
}
