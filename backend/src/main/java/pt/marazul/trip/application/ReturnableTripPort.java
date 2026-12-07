package pt.marazul.trip.application;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** A viagem em curso que se quer devolver. */
public interface ReturnableTripPort {
    Optional<ReturnableTrip> find(UUID tripId);

    record ReturnableTrip(UUID id, String guestId, UUID vehicleId, Instant startedAt) { }
}
