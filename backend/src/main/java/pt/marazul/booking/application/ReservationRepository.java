package pt.marazul.booking.application;

import pt.marazul.booking.domain.Reservation;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ReservationRepository {
    /** Serializa os pedidos concorrentes sobre a bicicleta até ao fim da transação (D12). */
    void lockVehicle(UUID vehicleId);

    List<Reservation> findOverlapping(UUID vehicleId, Instant startsAt, Instant endsAt);
    List<Reservation> findOccupyingBetween(Instant startsAt, Instant endsAt);
    List<Reservation> findForGuest(String guestId);
    Optional<Reservation> findById(UUID id);
    List<Reservation> findReservedStartedBefore(Instant instant);
    List<Reservation> findReservedInPickupWindow(Instant now);
    List<Reservation> findReservedForVehicle(UUID vehicleId);

    /** Lança ReservationConflict (BR7) ou ReservationRuleViolation BR8 quando a BD recusa. */
    Reservation insert(Reservation reservation);
    Optional<Reservation> findActiveForGuest(String guestId);
    void update(Reservation reservation);
    void delete(UUID id);
}
