package pt.marazul.trip.infrastructure;

import org.springframework.stereotype.Component;
import pt.marazul.autonomy.api.AutonomyApi;
import pt.marazul.trip.application.AutonomyPort;

import java.math.BigDecimal;
import java.util.Optional;

@Component
class AutonomyAdapter implements AutonomyPort {
    private final AutonomyApi autonomy;

    AutonomyAdapter(AutonomyApi autonomy) {
        this.autonomy = autonomy;
    }

    @Override
    public Optional<BigDecimal> returnRequirement(String destinationCode, String originHubCode) {
        return autonomy.returnRequirement(destinationCode, originHubCode);
    }

    @Override
    public boolean isBreached(BigDecimal requirement, int batteryPercentage) {
        return autonomy.isBreached(requirement, batteryPercentage);
    }
}
