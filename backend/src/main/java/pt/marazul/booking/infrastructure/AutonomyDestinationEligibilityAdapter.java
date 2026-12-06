package pt.marazul.booking.infrastructure;

import org.springframework.stereotype.Component;
import pt.marazul.autonomy.api.AutonomyApi;
import pt.marazul.booking.application.DestinationEligibilityPort;

import java.util.Optional;

@Component
public class AutonomyDestinationEligibilityAdapter implements DestinationEligibilityPort {
    private final AutonomyApi autonomy;

    public AutonomyDestinationEligibilityAdapter(AutonomyApi autonomy) {
        this.autonomy = autonomy;
    }

    @Override
    public Optional<Integer> requiredBatteryPercentage(String hubId, String destination) {
        return autonomy.requiredBatteryPercentage(hubId, destination);
    }
}
