package pt.marazul.trip.application;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public interface TripPaymentPort {
    Optional<TripSettlement> settlementOf(UUID tripId);

    Map<UUID, TripSettlement> settlementsOfGuest(String guestId);
}
