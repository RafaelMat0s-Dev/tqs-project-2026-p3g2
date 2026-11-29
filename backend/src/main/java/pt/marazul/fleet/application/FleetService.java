package pt.marazul.fleet.application;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import pt.marazul.fleet.domain.Vehicle;
import pt.marazul.fleet.domain.VehicleOperation;
import pt.marazul.fleet.domain.VehicleStatus;
import pt.marazul.shared.domain.BusinessRuleConflict;

@Service
public class FleetService {
    private final VehicleRepository vehicles;
    private final LowBatteryThresholdPort lowBatteryThreshold;

    public FleetService(VehicleRepository vehicles, LowBatteryThresholdPort lowBatteryThreshold) {
        this.vehicles = vehicles;
        this.lowBatteryThreshold = lowBatteryThreshold;
    }

    public Vehicle register(String code, String type, String baseHubCode) {
        if (vehicles.findByCode(code).isPresent()) {
            throw new BusinessRuleConflict("VEHICLE_CODE", "Já existe um veículo com o código " + code + ".");
        }
        return vehicles.save(Vehicle.register(UUID.randomUUID(), code, type, baseHubCode));
    }

    public Vehicle activate(UUID id) {
        return moveTo(id, VehicleOperation.ACTIVATE);
    }

    public Vehicle deactivate(UUID id) {
        return moveTo(id, VehicleOperation.DEACTIVATE);
    }

    public Vehicle retire(UUID id) {
        return moveTo(id, VehicleOperation.RETIRE);
    }

    public Vehicle markReserved(UUID id) {
        return moveTo(id, VehicleOperation.RESERVE);
    }

    public Vehicle release(UUID id) {
        return moveTo(id, VehicleOperation.RELEASE);
    }

    public Vehicle startTrip(UUID id) {
        return moveTo(id, VehicleOperation.START_TRIP);
    }

    public Vehicle endTrip(UUID id) {
        return moveTo(id, VehicleOperation.END_TRIP);
    }

    public Vehicle sendToMaintenance(UUID id) {
        return moveTo(id, VehicleOperation.SEND_TO_MAINTENANCE);
    }

    public Vehicle completeMaintenance(UUID id) {
        return moveTo(id, VehicleOperation.COMPLETE_MAINTENANCE);
    }

    public Optional<Vehicle> findById(UUID id) {
        return vehicles.findById(id);
    }

    public Optional<Vehicle> findByCode(String code) {
        return vehicles.findByCode(code);
    }

    public List<Vehicle> list(Optional<VehicleStatus> status, Optional<String> hub) {
        return vehicles.list(status, hub);
    }

    public List<Vehicle> list(Optional<VehicleStatus> status, Optional<String> hub, boolean lowBattery) {
        if (!lowBattery) {
            return list(status, hub);
        }
        int minimum = lowBatteryThreshold();
        return vehicles.list(status, hub).stream().filter(vehicle -> vehicle.hasLowBattery(minimum)).toList();
    }

    public int lowBatteryThreshold() {
        return lowBatteryThreshold.minimumBatteryPercentage();
    }

    public void applyReading(String code, int percentage, Instant readingAt) {
        vehicles.updateBatteryIfNewer(code, percentage, readingAt);
    }

    private Vehicle moveTo(UUID id, VehicleOperation operation) {
        Vehicle vehicle = vehicles.findById(id).orElseThrow(() -> new VehicleNotFound(id));
        vehicle.apply(operation);
        if (!vehicles.changeStatus(id, vehicle.status(), operation.target())) {
            throw new BusinessRuleConflict("VEHICLE_STATE_CHANGED",
                    "O estado do veículo " + vehicle.code() + " mudou entretanto; repita a operação.");
        }
        return vehicles.findById(id).orElseThrow(() -> new VehicleNotFound(id));
    }
}
