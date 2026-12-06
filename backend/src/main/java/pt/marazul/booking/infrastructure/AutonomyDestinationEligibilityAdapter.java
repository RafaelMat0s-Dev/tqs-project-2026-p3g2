package pt.marazul.booking.infrastructure;

import org.springframework.stereotype.Component;
import pt.marazul.booking.application.DestinationEligibilityPort;

import java.util.Optional;

@Component
public class AutonomyDestinationEligibilityAdapter implements DestinationEligibilityPort {
    @Override
    public Optional<Integer> requiredBatteryPercentage(String hubId, String destination) {
        throw new UnsupportedOperationException("SCRUM-34");
    }
}
