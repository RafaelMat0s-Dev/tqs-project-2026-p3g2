package pt.marazul.booking.infrastructure;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;
import pt.marazul.booking.application.ReservationRepository;
import pt.marazul.booking.domain.Reservation;
import pt.marazul.booking.domain.ReservationConflict;
import pt.marazul.booking.domain.ReservationRuleViolation;

@Repository
public class JpaReservationRepository implements ReservationRepository {
    private static final String NO_OVERLAP = "booking_reservation_no_overlap";
    private static final String ONE_ACTIVE_PER_GUEST = "booking_reservation_one_active_per_guest";

    private final ReservationJpaRepository jpa;

    public JpaReservationRepository(ReservationJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public List<Reservation> findOverlapping(UUID vehicleId, Instant startsAt, Instant endsAt) {
        return jpa.findActiveOverlapping(vehicleId, startsAt, endsAt).stream().map(ReservationEntity::toDomain).toList();
    }

    @Override
    public List<Reservation> findActiveForGuest(String guestId, Instant startsAt, Instant endsAt) {
        return jpa.findActiveOverlappingForGuest(guestId, startsAt, endsAt).stream().map(ReservationEntity::toDomain).toList();
    }

    @Override
    public Optional<Reservation> findById(UUID id) {
        return jpa.findById(id).map(ReservationEntity::toDomain);
    }

    @Override
    public List<Reservation> findReservedStartedBefore(Instant instant) {
        return jpa.findByStatusAndStartsAtBefore(Reservation.Status.RESERVED, instant).stream()
                .map(ReservationEntity::toDomain).toList();
    }

    @Override
    public Reservation save(Reservation reservation) {
        return jpa.save(new ReservationEntity(reservation)).toDomain();
    }

    @Override
    public Reservation insert(Reservation reservation) {
        jpa.lockVehicle(reservation.vehicleId());
        try {
            return jpa.saveAndFlush(new ReservationEntity(reservation)).toDomain();
        } catch (DataIntegrityViolationException e) {
            String violated = violatedConstraint(e);
            if (NO_OVERLAP.equals(violated)) {
                throw new ReservationConflict("O veículo já está reservado nesse período.");
            }
            if (ONE_ACTIVE_PER_GUEST.equals(violated)) {
                throw new ReservationRuleViolation("BR8", "O hóspede já tem uma reserva ou viagem ativa.");
            }
            throw e;
        }
    }

    @Override
    public Optional<Reservation> findActiveForGuest(String guestId) {
        return jpa.findFirstByGuestIdAndStatusNot(guestId, Reservation.Status.EXPIRED).map(ReservationEntity::toDomain);
    }

    @Override
    public void update(Reservation reservation) {
        save(reservation);
    }

    @Override
    public void delete(UUID id) {
        jpa.deleteById(id);
    }

    private static String violatedConstraint(DataIntegrityViolationException e) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof ConstraintViolationException cve && cve.getConstraintName() != null) {
                return cve.getConstraintName();
            }
        }
        String message = e.getMostSpecificCause().getMessage();
        if (message != null) {
            for (String name : new String[] {NO_OVERLAP, ONE_ACTIVE_PER_GUEST}) {
                if (message.contains(name)) {
                    return name;
                }
            }
        }
        return null;
    }
}
