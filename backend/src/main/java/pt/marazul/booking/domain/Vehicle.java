package pt.marazul.booking.domain;

import java.util.UUID;

public record Vehicle(UUID id, String code, String hubId, String type, int batteryPercentage, Status status) {
    public enum Status { AVAILABLE, RESERVED, IN_USE, MAINTENANCE, DISABLED, RETIRED }

    public Vehicle withStatus(Status newStatus) {
        return new Vehicle(id, code, hubId, type, batteryPercentage, newStatus);
    }

    public boolean inService() {
        return status != Status.MAINTENANCE && status != Status.DISABLED && status != Status.RETIRED;
    }
}
