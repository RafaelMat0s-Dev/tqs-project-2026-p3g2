package pt.marazul.trip.application;

import java.util.UUID;

public interface VehicleReturnPort {
    void parkAt(UUID vehicleId, String hubCode);

    /** Termina a viagem da bicicleta sem a estacionar num hub (fecho forçado). */
    void endTripInPlace(UUID vehicleId);
}
