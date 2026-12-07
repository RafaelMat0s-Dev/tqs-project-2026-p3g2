package pt.marazul.trip.application;

import pt.marazul.trip.domain.TripReturn;

import java.util.UUID;

public interface TripReturnRepository {
    boolean existsFor(UUID tripId);

    void save(TripReturn tripReturn);
}
