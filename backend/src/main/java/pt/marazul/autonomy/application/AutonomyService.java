package pt.marazul.autonomy.application;

import pt.marazul.autonomy.domain.EligibilityCalculator;

import java.util.Optional;

public class AutonomyService {
    private final RouteConsumptionPort consumption;
    private final MarginPort margin;

    public AutonomyService(RouteConsumptionPort consumption, MarginPort margin) {
        this.consumption = consumption;
        this.margin = margin;
    }

    public Optional<Route> route(String from, String to) {
        String destination = to == null ? "" : to.strip();
        if (destination.isEmpty() || destination.equals(from)) {
            return Optional.empty();
        }
        int marginTenthsPp = margin.marginTenthsPp();
        return consumption.consumptionTenthsPp(from, destination).map(tenths ->
                new Route(tenths, EligibilityCalculator.requiredBatteryPercentage(tenths, marginTenthsPp)));
    }
}
