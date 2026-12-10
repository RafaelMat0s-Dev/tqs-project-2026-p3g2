package pt.marazul.trip.application;

import java.util.Optional;
import java.util.UUID;

public interface TripPaymentPort {
    Optional<TripSettlement> settlementOf(UUID tripId);
}
