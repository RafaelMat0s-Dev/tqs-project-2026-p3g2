package pt.marazul.trip.api;

import java.time.Instant;
import java.util.UUID;

public record TripEnded(UUID tripId, UUID reservationId, String guestId, UUID vehicleId, String hubCode,
                        Instant startedAt, Instant endedAt, int contractVersion, long chargeCents, long surchargeCents,
                        long depositCents, String paymentAuthorizationId) {
}
