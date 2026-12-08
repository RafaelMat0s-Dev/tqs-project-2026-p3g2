package pt.marazul.fleet.application;

import java.util.Map;
import pt.marazul.fleet.domain.VehicleStatus;

public record FleetSnapshot(Map<VehicleStatus, Long> byStatus, long lowBattery) {
    public FleetSnapshot {
        byStatus = Map.copyOf(byStatus);
    }

    public long count(VehicleStatus status) {
        return byStatus.getOrDefault(status, 0L);
    }
}
