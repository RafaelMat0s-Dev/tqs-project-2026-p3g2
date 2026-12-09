package pt.marazul.booking.infrastructure;

import pt.marazul.booking.application.ReservationRepository;
import pt.marazul.booking.domain.Reservation;
import pt.marazul.booking.domain.ReservationConflict;
import pt.marazul.booking.domain.ReservationRuleViolation;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

public class InMemoryReservationRepository implements ReservationRepository {
    private final Map<UUID, Reservation> reservations = new ConcurrentHashMap<>();

    @Override
    public void lockVehicle(UUID vehicleId) {
        // sem transações em memória
    }

    @Override
    public List<Reservation> findOverlapping(UUID vehicleId, Instant startsAt, Instant endsAt) {
        return occupying()
                .filter(r -> r.vehicleId().equals(vehicleId))
                .filter(r -> r.startsAt().isBefore(endsAt) && startsAt.isBefore(r.endsAt()))
                .toList();
    }

    @Override
    public List<Reservation> findOccupyingBetween(Instant startsAt, Instant endsAt) {
        return occupying().filter(r -> r.startsAt().isBefore(endsAt) && startsAt.isBefore(r.endsAt())).toList();
    }

    @Override
    public List<Reservation> findForGuest(String guestId) {
        return occupying().filter(r -> r.guestId().equals(guestId)).sorted(Comparator.comparing(Reservation::startsAt)).toList();
    }

    @Override
    public Optional<Reservation> findById(UUID id) {
        return Optional.ofNullable(reservations.get(id));
    }

    @Override
    public List<Reservation> findReservedStartedBefore(Instant instant) {
        return reservations.values().stream()
                .filter(r -> r.status() == Reservation.Status.RESERVED)
                .filter(r -> r.startsAt().isBefore(instant))
                .toList();
    }

    @Override
    public List<Reservation> findReservedInPickupWindow(Instant now) {
        return reservations.values().stream()
                .filter(r -> r.status() == Reservation.Status.RESERVED)
                .filter(r -> !r.startsAt().isAfter(now) && r.expiresAt().isAfter(now))
                .toList();
    }

    @Override
    public List<Reservation> findReservedForVehicle(UUID vehicleId) {
        return reservations.values().stream()
                .filter(r -> r.status() == Reservation.Status.RESERVED)
                .filter(r -> r.vehicleId().equals(vehicleId))
                .toList();
    }

    private Reservation save(Reservation reservation) {
        reservations.put(reservation.id(), reservation);
        return reservation;
    }

    @Override
    public synchronized Reservation insert(Reservation reservation) {
        if (!findOverlapping(reservation.vehicleId(), reservation.startsAt(), reservation.endsAt()).isEmpty()) {
            throw new ReservationConflict("A bicicleta já está reservada nesse período.");
        }
        if (findActiveForGuest(reservation.guestId()).isPresent()) {
            throw new ReservationRuleViolation("BR8", "O hóspede já tem uma reserva ativa.");
        }
        return save(reservation);
    }

    @Override
    public Optional<Reservation> findActiveForGuest(String guestId) {
        return occupying().filter(r -> r.guestId().equals(guestId)).findFirst();
    }

    @Override
    public void update(Reservation reservation) {
        save(reservation);
    }

    @Override
    public void delete(UUID id) {
        reservations.remove(id);
    }

    public void clear() {
        reservations.clear();
    }

    private Stream<Reservation> occupying() {
        return reservations.values().stream().filter(Reservation::occupiesCalendar);
    }
}
