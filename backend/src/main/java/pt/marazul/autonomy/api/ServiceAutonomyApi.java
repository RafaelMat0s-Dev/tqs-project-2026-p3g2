package pt.marazul.autonomy.api;

import org.springframework.stereotype.Component;
import pt.marazul.autonomy.application.AutonomyService;
import pt.marazul.autonomy.application.ReturnRequirementService;
import pt.marazul.autonomy.application.Route;
import pt.marazul.autonomy.domain.EligibilityCalculator;

import java.util.Optional;

@Component
public class ServiceAutonomyApi implements AutonomyApi {
    private final AutonomyService service;
    private final ReturnRequirementService returnRequirements;

    public ServiceAutonomyApi(AutonomyService service, ReturnRequirementService returnRequirements) {
        this.service = service;
        this.returnRequirements = returnRequirements;
    }

    @Override
    public Optional<Route> route(String from, String to) {
        return service.route(from, to);
    }

    @Override
    public Optional<Integer> requiredBatteryPercentage(String from, String to) {
        return service.route(from, to).map(Route::requiredBatteryPercentage);
    }

    @Override
    public Optional<Integer> returnRequirementTenthsPp(String destinationCode, String originHubCode) {
        return returnRequirements.returnRequirementTenthsPp(destinationCode, originHubCode);
    }

    @Override
    public boolean returnBreached(int requirementTenthsPp, int batteryPercentage) {
        return EligibilityCalculator.isBreached(batteryPercentage, requirementTenthsPp);
    }
}
