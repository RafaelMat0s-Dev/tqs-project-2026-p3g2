package pt.marazul.trip.application;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Optional;

public interface AutonomyPort {
    Optional<BigDecimal> returnRequirement(String destinationCode, String originHubCode);

    boolean isBreached(BigDecimal requirement, int batteryPercentage);

    /** BR5: recusa o desbloqueio se o regresso previsto do ponto de interesse passar a hora-limite. */
    void requireReturnBeforeDeadline(String originHubCode, String destinationCode, Instant unlockAt,
                                     LocalTime deadline, int roundTripSpeedKmh, ZoneId zone);
}
