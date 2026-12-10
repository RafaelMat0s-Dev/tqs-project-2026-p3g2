package pt.marazul.payment.application;

import java.util.UUID;

public class ChargeAlreadyRecorded extends RuntimeException {
    public ChargeAlreadyRecorded(UUID tripId) {
        super("O encargo da viagem " + tripId + " já foi registado.");
    }
}
