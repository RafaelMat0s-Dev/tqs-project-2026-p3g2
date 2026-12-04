package pt.marazul.booking.infrastructure;

import pt.marazul.booking.application.ReservationRepository;
import pt.marazul.booking.domain.Reservation;
import pt.marazul.booking.domain.ReservationConflict;
import pt.marazul.booking.domain.ReservationRuleViolation;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

public class InMemoryReservationRepository implements ReservationRepository {
    private final Map<UUID, Reservation> reservations = new ConcurrentHashMap<>();

    @Override
    public List<Reservation> findOverlapping(UUID vehicleId, Instant startsAt, Instant endsAt) {
        return notExpired()
                .filter(r -> r.vehicleId().equals(vehicleId))
                .filter(r -> r.startsAt().isBefore(endsAt) && startsAt.isBefore(r.endsAt()))
                .toList();
    }

    // sem @Override: sai do porto na Task 6
    public List<Reservation> findActiveForGuest(String guestId, Instant startsAt, Instant endsAt) {
        return notExpired()
                .filter(r -> r.guestId().equals(guestId))
                .filter(r -> r.startsAt().isBefore(endsAt) && startsAt.isBefore(r.endsAt()))
                .toList();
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

    // sem @Override: sai do porto na Task 6 (os testes usam insert/update)
    public Reservation save(Reservation reservation) {
        reservations.put(reservation.id(), reservation);
        return reservation;
    }

    @Override
    public synchronized Reservation insert(Reservation reservation) {
        if (!findOverlapping(reservation.vehicleId(), reservation.startsAt(), reservation.endsAt()).isEmpty()) {
            throw new ReservationConflict("O veículo já está reservado nesse período.");
        }
        if (findActiveForGuest(reservation.guestId()).isPresent()) {
            throw new ReservationRuleViolation("BR8", "O hóspede já tem uma reserva ativa.");
        }
        return save(reservation);
    }

    @Override
    public Optional<Reservation> findActiveForGuest(String guestId) {
        return notExpired().filter(r -> r.guestId().equals(guestId)).findFirst();
    }

    @Override
    public void update(Reservation reservation) {
        save(reservation);
    }

    @Override
    public void delete(UUID id) {
        reservations.remove(id);
    }

    private Stream<Reservation> notExpired() {
        return reservations.values().stream().filter(r -> r.status() != Reservation.Status.EXPIRED);
    }
}
