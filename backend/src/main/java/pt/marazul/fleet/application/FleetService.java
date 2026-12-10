package pt.marazul.fleet.application;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import pt.marazul.fleet.domain.Vehicle;
import pt.marazul.fleet.domain.VehicleOperation;
import pt.marazul.fleet.domain.VehicleStatus;
import pt.marazul.shared.domain.BusinessRuleConflict;

@Service
public class FleetService {
    private static final Logger log = LoggerFactory.getLogger(FleetService.class);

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
        Vehicle vehicle = vehicles.findById(id).orElseThrow(() -> new VehicleNotFound(id));
        vehicle.apply(VehicleOperation.END_TRIP);
        if (!vehicles.finishTrip(id)) {
            throw stateChanged(vehicle);
        }
        return vehicles.findById(id).orElseThrow(() -> new VehicleNotFound(id));
    }

    public Vehicle endTripAt(UUID id, String hubCode) {
        Vehicle vehicle = vehicles.findById(id).orElseThrow(() -> new VehicleNotFound(id));
        vehicle.apply(VehicleOperation.END_TRIP);
        if (!vehicles.finishTripAt(id, hubCode)) {
            throw stateChanged(vehicle);
        }
        return vehicles.findById(id).orElseThrow(() -> new VehicleNotFound(id));
    }

    public Vehicle takeOutOfService(UUID id) {
        Vehicle vehicle = vehicles.findById(id).orElseThrow(() -> new VehicleNotFound(id));
        if (vehicle.status() == VehicleStatus.MAINTENANCE) {
            return vehicle;
        }
        if (vehicle.status() == VehicleStatus.IN_USE) {
            if (!vehicles.markMaintenancePending(id)) {
                throw stateChanged(vehicle);
            }
            return vehicles.findById(id).orElseThrow(() -> new VehicleNotFound(id));
        }
        return moveTo(id, VehicleOperation.SEND_TO_MAINTENANCE);
    }

    public Vehicle returnFromMaintenance(UUID id) {
        Vehicle vehicle = vehicles.findById(id).orElseThrow(() -> new VehicleNotFound(id));
        if (vehicle.status() == VehicleStatus.MAINTENANCE) {
            return moveTo(id, VehicleOperation.COMPLETE_MAINTENANCE);
        }
        if (vehicle.status() == VehicleStatus.IN_USE) {
            if (!vehicles.clearMaintenancePending(id)) {
                throw stateChanged(vehicle);
            }
            return vehicles.findById(id).orElseThrow(() -> new VehicleNotFound(id));
        }
        return vehicle;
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
        return list(status, hub, false);
    }

    public List<Vehicle> list(Optional<VehicleStatus> status, Optional<String> hub, boolean lowBattery) {
        List<Vehicle> listed = vehicles.list(status, hub);
        List<Vehicle> result = lowBattery ? onlyLowBattery(listed) : listed;
        log.atDebug().addKeyValue("status", status.map(Enum::name).orElse("ALL"))
                .addKeyValue("hub", hub.orElse("ALL")).addKeyValue("lowBattery", lowBattery)
                .addKeyValue("rule", "BR1").addKeyValue("count", result.size()).log("Frota listada");
        return result;
    }

    public FleetSnapshot snapshot() {
        return new FleetSnapshot(vehicles.countByStatus(), vehicles.countBelowBattery(lowBatteryThreshold()));
    }

    public int lowBatteryThreshold() {
        return lowBatteryThreshold.minimumBatteryPercentage();
    }

    public void applyReading(String code, int percentage, Instant readingAt) {
        vehicles.updateBatteryIfNewer(code, percentage, readingAt);
    }

    private List<Vehicle> onlyLowBattery(List<Vehicle> candidates) {
        int minimum = lowBatteryThreshold();
        return candidates.stream().filter(vehicle -> vehicle.hasLowBattery(minimum)).toList();
    }

    private Vehicle moveTo(UUID id, VehicleOperation operation) {
        Vehicle vehicle = vehicles.findById(id).orElseThrow(() -> new VehicleNotFound(id));
        vehicle.apply(operation);
        if (!vehicles.changeStatus(id, vehicle.status(), operation.target())) {
            throw stateChanged(vehicle);
        }
        return vehicles.findById(id).orElseThrow(() -> new VehicleNotFound(id));
    }

    private static BusinessRuleConflict stateChanged(Vehicle vehicle) {
        return new BusinessRuleConflict("VEHICLE_STATE_CHANGED",
                "O estado do veículo " + vehicle.code() + " mudou entretanto; repita a operação.");
    }
}
