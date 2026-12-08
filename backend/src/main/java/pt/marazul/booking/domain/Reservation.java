package pt.marazul.booking.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

public record Reservation(UUID id, UUID vehicleId, String guestId, Instant startsAt, Instant expiresAt, Instant endsAt,
                          Status status, long depositCents, String paymentAuthorizationId, int contractVersion) {
    public enum Status { RESERVED, CONVERTED, EXPIRED }

    public static Reservation immediate(UUID id, UUID vehicleId, String guestId, Instant now, Duration pickupWindow,
                                        Duration maxDuration, long depositCents, int contractVersion) {
        return new Reservation(id, vehicleId, guestId, now, now.plus(pickupWindow), now.plus(maxDuration), Status.RESERVED,
                depositCents, null, contractVersion);
    }

    public Reservation withAuthorization(String authorizationId) {
        return new Reservation(id, vehicleId, guestId, startsAt, expiresAt, endsAt, status, depositCents, authorizationId, contractVersion);
    }

    public Reservation withStatus(Status newStatus) {
        return new Reservation(id, vehicleId, guestId, startsAt, expiresAt, endsAt, newStatus, depositCents, paymentAuthorizationId, contractVersion);
    }
}
