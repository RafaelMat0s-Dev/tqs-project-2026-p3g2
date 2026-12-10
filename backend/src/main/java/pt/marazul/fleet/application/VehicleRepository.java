package pt.marazul.fleet.application;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import pt.marazul.fleet.domain.Vehicle;
import pt.marazul.fleet.domain.VehicleStatus;

public interface VehicleRepository {
    Vehicle save(Vehicle vehicle);

    Optional<Vehicle> findById(UUID id);

    Optional<Vehicle> findByCode(String code);

    List<Vehicle> list(Optional<VehicleStatus> status, Optional<String> hub);

    Map<VehicleStatus, Long> countByStatus();

    long countBelowBattery(int minimum);

    boolean changeStatus(UUID id, VehicleStatus from, VehicleStatus to);

    boolean markMaintenancePending(UUID id);

    boolean clearMaintenancePending(UUID id);

    boolean finishTrip(UUID id);

    boolean finishTripAt(UUID id, String hubCode);

    boolean updateBatteryIfNewer(String code, int pct, Instant readingAt);
}
