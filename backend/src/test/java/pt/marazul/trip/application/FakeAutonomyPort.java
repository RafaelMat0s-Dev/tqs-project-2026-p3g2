package pt.marazul.trip.application;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class FakeAutonomyPort implements AutonomyPort {
    final List<String> asked = new ArrayList<>();
    private final BigDecimal requirement;

    public FakeAutonomyPort(BigDecimal requirement) {
        this.requirement = requirement;
    }

    @Override
    public Optional<BigDecimal> returnRequirement(String destinationCode, String originHubCode) {
        asked.add(destinationCode + ">" + originHubCode);
        return Optional.ofNullable(requirement);
    }

    @Override
    public boolean isBreached(BigDecimal requirement, int batteryPercentage) {
        return requirement.compareTo(BigDecimal.valueOf(batteryPercentage)) > 0;
    }
}
