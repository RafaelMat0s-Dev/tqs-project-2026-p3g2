package pt.marazul.trip.application;

import java.util.UUID;

/** A viagem não existe ou é de outro hóspede: nos dois casos responde-se 404, para não revelar que existe. */
public class ReturnTripNotFound extends RuntimeException {
    public ReturnTripNotFound(UUID tripId) {
        super("Não encontrámos a viagem " + tripId + ".");
    }
}
