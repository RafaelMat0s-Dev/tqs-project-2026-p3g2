package pt.marazul.trip.application;

import java.math.BigDecimal;
import java.util.Optional;

public interface AutonomyPort {
    Optional<BigDecimal> returnRequirement(String destinationCode, String originHubCode);

    boolean isBreached(BigDecimal requirement, int batteryPercentage);
}
