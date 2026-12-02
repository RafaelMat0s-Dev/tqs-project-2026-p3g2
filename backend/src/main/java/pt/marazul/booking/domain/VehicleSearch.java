package pt.marazul.booking.domain;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

public final class VehicleSearch {
    private static final Comparator<HubVehicle> FULLEST_FIRST =
            Comparator.comparingInt(HubVehicle::batteryPercentage).reversed().thenComparing(HubVehicle::code);

    private VehicleSearch() {
    }

    public static boolean isReservable(Vehicle.Status status, int batteryPercentage, int minimumBatteryPercentage) {
        return status == Vehicle.Status.AVAILABLE && batteryPercentage >= minimumBatteryPercentage;
    }

    public static List<HubVehicle> reservable(List<HubVehicle> atHub, Optional<String> type, int minimumBatteryPercentage) {
        Optional<String> wanted = type.map(String::strip).filter(t -> !t.isEmpty());
        return atHub.stream()
                .filter(vehicle -> vehicle.isReservable(minimumBatteryPercentage))
                .filter(vehicle -> wanted.map(t -> t.equalsIgnoreCase(vehicle.type())).orElse(true))
                .sorted(FULLEST_FIRST)
                .toList();
    }
}
