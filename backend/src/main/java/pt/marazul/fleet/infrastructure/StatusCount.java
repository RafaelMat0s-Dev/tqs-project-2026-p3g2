package pt.marazul.fleet.infrastructure;

import pt.marazul.fleet.domain.VehicleStatus;

public record StatusCount(VehicleStatus status, long total) {
}
