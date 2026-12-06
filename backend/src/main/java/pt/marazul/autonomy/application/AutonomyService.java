package pt.marazul.autonomy.application;

import pt.marazul.autonomy.application.Route;

import java.util.Optional;

public class AutonomyService {
    public AutonomyService(RouteConsumptionPort consumption, MarginPort margin) {
    }

    public Optional<Route> route(String from, String to) {
        throw new UnsupportedOperationException("skeleton");
    }
}
