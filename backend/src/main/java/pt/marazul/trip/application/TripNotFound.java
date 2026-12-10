package pt.marazul.trip.application;

import java.util.UUID;

public class TripNotFound extends RuntimeException {
    public TripNotFound(UUID tripId) {
        super("Não existe a viagem " + tripId + ".");
    }
}
