package pt.marazul.trip.application;

import pt.marazul.trip.domain.ReturnWarning;
import pt.marazul.trip.domain.Trip;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TripRepository {
    Trip save(Trip trip);

    Optional<Trip> findById(UUID id);

    List<Trip> findByGuest(String guestId);

    Optional<Trip> findLatestOfVehicle(String vehicleCode);

    /** Grava o aviso só se a viagem ainda não tiver um; devolve se foi esta chamada que o gravou. */
    boolean recordReturnWarning(UUID tripId, ReturnWarning warning);
}
