package pt.marazul.trip.application;

import pt.marazul.shared.domain.BusinessRuleViolation;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class FakeAutonomyPort implements AutonomyPort {
    final List<String> asked = new ArrayList<>();
    final List<String> deadlineChecks = new ArrayList<>();
    private final BigDecimal requirement;
    private boolean refuseTheDeadline;

    public FakeAutonomyPort(BigDecimal requirement) {
        this.requirement = requirement;
    }

    FakeAutonomyPort refusingTheDeadline() {
        refuseTheDeadline = true;
        return this;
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

    @Override
    public void requireReturnBeforeDeadline(String originHubCode, String destinationCode, Instant unlockAt,
                                            LocalTime deadline, int roundTripSpeedKmh, ZoneId zone) {
        deadlineChecks.add(originHubCode + ">" + destinationCode + " " + unlockAt + " " + deadline + " "
                + roundTripSpeedKmh + " km/h " + zone);
        if (refuseTheDeadline) {
            throw new BusinessRuleViolation("BR5", "O regresso previsto passa a hora-limite.");
        }
    }
}
