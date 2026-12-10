package pt.marazul.autonomy.application;

import pt.marazul.autonomy.domain.EligibilityCalculator;

import java.util.Optional;

public class AutonomyService {
    private final RouteConsumptionPort consumption;
    private final MarginPort margin;
    private final DestinationPort destinations;

    public AutonomyService(RouteConsumptionPort consumption, MarginPort margin, DestinationPort destinations) {
        this.consumption = consumption;
        this.margin = margin;
        this.destinations = destinations;
    }

    public Optional<Route> route(String from, String to) {
        String destination = to == null ? "" : to.strip();
        if (destination.isEmpty() || destination.equals(from)) {
            return Optional.empty();
        }
        int marginTenthsPp = margin.marginTenthsPp();
        Optional<Integer> outbound = consumption.consumptionTenthsPp(from, destination);
        if (outbound.isEmpty() || !isPointOfInterest(destination)) {
            return outbound.map(tenths ->
                    new Route(tenths, EligibilityCalculator.requiredBatteryPercentage(tenths, marginTenthsPp)));
        }
        int outboundTenths = outbound.get();
        return consumption.consumptionTenthsPp(destination, from).map(returnTenths ->
                new Route(outboundTenths + returnTenths,
                        EligibilityCalculator.requiredRoundTripPercentage(outboundTenths, returnTenths, marginTenthsPp)));
    }

    private boolean isPointOfInterest(String code) {
        return destinations.find(code).map(found -> !found.hasHub()).orElse(false);
    }
}
