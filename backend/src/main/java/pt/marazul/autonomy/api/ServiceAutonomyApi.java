package pt.marazul.autonomy.api;

import org.springframework.stereotype.Component;
import pt.marazul.autonomy.application.AutonomyService;
import pt.marazul.autonomy.application.ReturnDeadlineService;
import pt.marazul.autonomy.application.ReturnRequirementService;
import pt.marazul.autonomy.application.Route;
import pt.marazul.autonomy.domain.EligibilityCalculator;

import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Optional;

@Component
public class ServiceAutonomyApi implements AutonomyApi {
    private final AutonomyService service;
    private final ReturnRequirementService returnRequirements;
    private final ReturnDeadlineService returnDeadlines;

    public ServiceAutonomyApi(AutonomyService service, ReturnRequirementService returnRequirements,
                              ReturnDeadlineService returnDeadlines) {
        this.service = service;
        this.returnRequirements = returnRequirements;
        this.returnDeadlines = returnDeadlines;
    }

    @Override
    public void requireReturnBeforeDeadline(String originHubCode, String destinationCode, Instant unlockAt,
                                            LocalTime deadline, int speedKmh, ZoneId zone) {
        returnDeadlines.requireReturnBeforeDeadline(originHubCode, destinationCode, unlockAt, deadline, speedKmh, zone);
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
