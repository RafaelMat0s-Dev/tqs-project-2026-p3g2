package pt.marazul.autonomy.api;

import org.springframework.stereotype.Component;
import pt.marazul.autonomy.application.Route;

import java.util.Optional;

@Component
public class ServiceAutonomyApi implements AutonomyApi {
    @Override
    public Optional<Route> route(String from, String to) {
        throw new UnsupportedOperationException("skeleton");
    }
}
