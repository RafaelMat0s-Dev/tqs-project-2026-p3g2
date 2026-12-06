package pt.marazul.network.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pt.marazul.network.application.LocationService;
import pt.marazul.network.domain.Location;

import java.util.List;

@RestController
public class LocationController {
    private final LocationService service;

    public LocationController(LocationService service) {
        this.service = service;
    }

    @PostMapping("/api/hubs")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('COORDINATOR', 'TECHNICIAN')")
    public LocationView createHub(@Valid @RequestBody CreateHubRequest request) {
        return LocationView.of(service.register(
                Location.hub(request.code(), request.name(), request.latitude(), request.longitude(), request.docks())));
    }

    @PostMapping("/api/points-of-interest")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('COORDINATOR', 'TECHNICIAN')")
    public LocationView createPointOfInterest(@Valid @RequestBody CreatePointOfInterestRequest request) {
        return LocationView.of(service.register(
                Location.pointOfInterest(request.code(), request.name(), request.latitude(), request.longitude())));
    }

    @GetMapping("/api/locations")
    public List<LocationView> network() {
        return service.network().stream().map(LocationView::of).toList();
    }

    public record CreateHubRequest(
            @NotNull String code,
            @NotNull String name,
            @NotNull Double latitude,
            @NotNull Double longitude,
            @NotNull Integer docks) {
    }

    public record CreatePointOfInterestRequest(
            @NotNull String code,
            @NotNull String name,
            @NotNull Double latitude,
            @NotNull Double longitude) {
    }
}
