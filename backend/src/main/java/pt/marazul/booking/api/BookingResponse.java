package pt.marazul.booking.api;

import pt.marazul.booking.domain.Reservation;

import java.time.Instant;
import java.util.UUID;

public record BookingResponse(UUID id, UUID vehicleId, String vehicleCode, String hubId, String status, Instant startsAt,
                              Instant expiresAt, Instant endsAt, long depositCents, Instant cancelledAt) {
    static BookingResponse of(Reservation reservation, String vehicleCode, String hubId) {
        return new BookingResponse(reservation.id(), reservation.vehicleId(), vehicleCode, hubId, reservation.status().name(),
                reservation.startsAt(), reservation.expiresAt(), reservation.endsAt(), reservation.depositCents(),
                reservation.cancelledAt());
    }
}
