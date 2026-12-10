package pt.marazul.trip.application;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface ReturnableTripPort {
    Optional<ReturnableTrip> lockForReturn(UUID tripId);

    record ReturnableTrip(UUID id, UUID reservationId, String guestId, UUID vehicleId, Instant startedAt) { }
}
