package pt.marazul.booking.domain;

import java.util.UUID;

public record HubVehicle(UUID id, String code, String hubId, String type, int batteryPercentage, Vehicle.Status status) {
    public boolean isReservable(int minimumBatteryPercentage) {
        return VehicleSearch.isReservable(status, batteryPercentage, minimumBatteryPercentage);
    }
}
