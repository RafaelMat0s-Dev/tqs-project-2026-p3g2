package pt.marazul.trip.application;

import java.time.Instant;
import java.util.UUID;

public record ReservationSnapshot(UUID id, UUID vehicleId, String guestId, Instant startsAt, State state, int contractVersion,
                                  long depositCents, String paymentAuthorizationId) {
    public enum State { RESERVED, CONVERTED, EXPIRED, COMPLETED }
}
