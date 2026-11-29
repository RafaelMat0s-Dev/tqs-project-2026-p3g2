package pt.marazul.fleet.domain;

import static pt.marazul.fleet.domain.VehicleStatus.AVAILABLE;
import static pt.marazul.fleet.domain.VehicleStatus.DISABLED;
import static pt.marazul.fleet.domain.VehicleStatus.IN_USE;
import static pt.marazul.fleet.domain.VehicleStatus.MAINTENANCE;
import static pt.marazul.fleet.domain.VehicleStatus.RESERVED;
import static pt.marazul.fleet.domain.VehicleStatus.RETIRED;

import java.util.EnumSet;
import java.util.Set;

public enum VehicleOperation {
    ACTIVATE(AVAILABLE, DISABLED, MAINTENANCE),
    DEACTIVATE(DISABLED, AVAILABLE),
    RETIRE(RETIRED, DISABLED, MAINTENANCE),
    RESERVE(RESERVED, AVAILABLE),
    RELEASE(AVAILABLE, RESERVED),
    START_TRIP(IN_USE, RESERVED),
    END_TRIP(AVAILABLE, IN_USE),
    SEND_TO_MAINTENANCE(MAINTENANCE, AVAILABLE, RESERVED, DISABLED, IN_USE),
    COMPLETE_MAINTENANCE(AVAILABLE, MAINTENANCE);

    private final VehicleStatus target;
    private final Set<VehicleStatus> sources;

    VehicleOperation(VehicleStatus target, VehicleStatus first, VehicleStatus... rest) {
        this.target = target;
        this.sources = Set.copyOf(EnumSet.of(first, rest));
    }

    public VehicleStatus target() {
        return target;
    }

    public boolean accepts(VehicleStatus from) {
        return sources.contains(from);
    }
}
