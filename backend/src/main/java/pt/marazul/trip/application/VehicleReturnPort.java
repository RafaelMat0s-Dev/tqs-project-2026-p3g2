package pt.marazul.trip.application;

import java.util.UUID;

/** Deixa a bicicleta Disponível no hub da devolução. */
public interface VehicleReturnPort {
    void parkAt(UUID vehicleId, String hubCode);
}
