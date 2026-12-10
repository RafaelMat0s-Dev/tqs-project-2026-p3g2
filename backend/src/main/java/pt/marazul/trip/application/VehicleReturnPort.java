package pt.marazul.trip.application;

import java.util.UUID;

public interface VehicleReturnPort {
    void parkAt(UUID vehicleId, String hubCode);
}
