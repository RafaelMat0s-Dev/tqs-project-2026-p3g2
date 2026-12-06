package pt.marazul.autonomy.api;

import org.springframework.stereotype.Component;
import pt.marazul.autonomy.application.AutonomyService;
import pt.marazul.autonomy.application.Route;

import java.util.Optional;

@Component
public class ServiceAutonomyApi implements AutonomyApi {
    private final AutonomyService service;

    public ServiceAutonomyApi(AutonomyService service) {
        this.service = service;
    }

    @Override
    public Optional<Route> route(String from, String to) {
        return service.route(from, to);
    }

    @Override
    public Optional<Integer> requiredBatteryPercentage(String from, String to) {
        return service.route(from, to).map(Route::requiredBatteryPercentage);
    }
}
