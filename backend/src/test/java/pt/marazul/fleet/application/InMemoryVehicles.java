package pt.marazul.fleet.application;

import java.time.Instant;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.EnumMap;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import pt.marazul.fleet.domain.Vehicle;
import pt.marazul.fleet.domain.VehicleStatus;

public class InMemoryVehicles implements VehicleRepository {
    private final Map<UUID, Vehicle> store = new LinkedHashMap<>();
    private final Set<UUID> maintenancePending = new HashSet<>();

    @Override
    public Vehicle save(Vehicle vehicle) {
        store.put(vehicle.id(), vehicle);
        return vehicle;
    }

    public boolean changeStatusConflicts;
    public final List<String> changes = new java.util.ArrayList<>();

    @Override
    public boolean changeStatus(UUID id, VehicleStatus from, VehicleStatus to) {
        changes.add(from + ">" + to);
        Vehicle v = store.get(id);
        if (changeStatusConflicts || v == null || v.status() != from) {
            return false;
        }
        store.put(id, v.moveTo(to));
        return true;
    }

    @Override
    public boolean markMaintenancePending(UUID id) {
        Vehicle v = store.get(id);
        return !changeStatusConflicts && v != null && v.status() == VehicleStatus.IN_USE && maintenancePending.add(id);
    }

    @Override
    public boolean clearMaintenancePending(UUID id) {
        Vehicle v = store.get(id);
        if (changeStatusConflicts || v == null || v.status() != VehicleStatus.IN_USE) {
            return false;
        }
        maintenancePending.remove(id);
        return true;
    }

    @Override
    public boolean finishTrip(UUID id) {
        Vehicle v = store.get(id);
        VehicleStatus target = maintenancePending.contains(id) ? VehicleStatus.MAINTENANCE : VehicleStatus.AVAILABLE;
        changes.add(VehicleStatus.IN_USE + ">" + target);
        if (changeStatusConflicts || v == null || v.status() != VehicleStatus.IN_USE) {
            return false;
        }
        maintenancePending.remove(id);
        store.put(id, v.moveTo(target));
        return true;
    }

    @Override
    public boolean finishTripAt(UUID id, String hubCode) {
        Vehicle before = store.get(id);
        if (!finishTrip(id)) {
            return false;
        }
        Vehicle after = store.get(id);
        store.put(id, new Vehicle(after.id(), after.code(), after.type(), hubCode, after.status(),
                before.batteryPercentage(), before.lastReadingAt()));
        return true;
    }

    @Override
    public Optional<Vehicle> findById(UUID id) {
        return Optional.ofNullable(store.get(id));
    }

    @Override
    public Optional<Vehicle> findByCode(String code) {
        return store.values().stream().filter(v -> v.code().equals(code)).findFirst();
    }

    @Override
    public List<Vehicle> list(Optional<VehicleStatus> status, Optional<String> hub) {
        return store.values().stream()
                .filter(v -> status.map(s -> v.status() == s).orElse(true))
                .filter(v -> hub.map(h -> v.baseHubCode().equals(h)).orElse(true))
                .toList();
    }

    @Override
    public boolean updateBatteryIfNewer(String code, int pct, Instant readingAt) {
        return findByCode(code).map(v -> {
            Vehicle updated = v.withBattery(pct, readingAt);
            store.put(v.id(), updated);
            return updated != v;
        }).orElse(false);
    }

    @Override
    public Map<VehicleStatus, Long> countByStatus() {
        Map<VehicleStatus, Long> counts = new EnumMap<>(VehicleStatus.class);
        store.values().forEach(v -> counts.merge(v.status(), 1L, Long::sum));
        return counts;
    }

    @Override
    public long countBelowBattery(int minimum) {
        return store.values().stream().filter(v -> v.hasLowBattery(minimum)).count();
    }

    public Vehicle seed(String code, String hub, VehicleStatus status) {
        Vehicle v = Vehicle.register(UUID.randomUUID(), code, "BICYCLE", hub);
        return save(new Vehicle(v.id(), v.code(), v.type(), v.baseHubCode(), status, null, null));
    }
}
