package pt.marazul.network.api;

import org.springframework.stereotype.Component;
import pt.marazul.network.application.LocationService;

import java.util.List;

@Component
public class NetworkApi {
    private final LocationService service;

    public NetworkApi(LocationService service) {
        this.service = service;
    }

    public List<LocationView> network() {
        return service.network().stream().map(LocationView::of).toList();
    }
}
