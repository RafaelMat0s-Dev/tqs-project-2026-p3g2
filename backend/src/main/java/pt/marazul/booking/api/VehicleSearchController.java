package pt.marazul.booking.api;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pt.marazul.booking.application.VehicleSearchService;
import pt.marazul.booking.domain.HubVehicle;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@RestController
@RequestMapping("/api/hubs")
public class VehicleSearchController {
    private final VehicleSearchService search;

    public VehicleSearchController(VehicleSearchService search) {
        this.search = search;
    }

    @GetMapping("/{hubId}/vehicles")
    public List<AvailableVehicleView> search(@PathVariable String hubId, @RequestParam(required = false) String type,
                                              @RequestParam(required = false) String destino) {
        return search.search(hubId, Optional.ofNullable(type), Optional.ofNullable(destino)).stream().map(AvailableVehicleView::from).toList();
    }

    public record AvailableVehicleView(UUID id, String code, String type, int batteryPercentage) {
        static AvailableVehicleView from(HubVehicle vehicle) {
            return new AvailableVehicleView(vehicle.id(), vehicle.code(), vehicle.type(), vehicle.batteryPercentage());
        }
    }
}
