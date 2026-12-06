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
        if (to == null || to.isBlank() || to.equals(from)) {
            return Optional.empty();
        }
        int marginTenthsPp = margin.marginTenthsPp();
        return consumption.consumptionTenthsPp(from, to).map(tenths ->
                new Route(tenths, EligibilityCalculator.requiredBatteryPercentage(tenths, marginTenthsPp)));
    }
}
