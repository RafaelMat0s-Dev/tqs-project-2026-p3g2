package pt.marazul.trip.application;

import java.util.UUID;

public class ReturnTripNotFound extends RuntimeException {
    public ReturnTripNotFound(UUID tripId) {
        super("Não encontrámos a viagem " + tripId + ".");
    }
}
