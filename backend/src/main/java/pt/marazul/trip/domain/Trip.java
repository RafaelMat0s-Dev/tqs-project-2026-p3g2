package pt.marazul.trip.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record Trip(
        UUID id,
        UUID reservationId,
        UUID vehicleId,
        String vehicleCode,
        String guestId,
        Instant startedAt,
        String originHubCode,
        String destinationCode,
        BigDecimal returnRequiredPercentage,
        ReturnWarning returnWarning) {

    public Trip withReturnWarning(ReturnWarning warning) {
        return new Trip(id, reservationId, vehicleId, vehicleCode, guestId, startedAt, originHubCode, destinationCode,
                returnRequiredPercentage, warning);
    }

    public boolean hasReturnWarning() {
        return returnWarning != null;
    }

    public boolean awaitsReturnWarning() {
        return returnRequiredPercentage != null && !hasReturnWarning();
    }

    public boolean isOwnedBy(String guest) {
        return guestId.equals(guest);
    }
}
