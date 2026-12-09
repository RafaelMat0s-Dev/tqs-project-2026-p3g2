package pt.marazul.booking.infrastructure;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import jakarta.persistence.EntityManager;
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
    private static final List<Reservation.Status> OCCUPYING = List.of(Reservation.Status.RESERVED, Reservation.Status.CONVERTED);
    private static final String ONE_ACTIVE_PER_GUEST = "booking_reservation_one_active_per_guest";

    private final ReservationJpaRepository jpa;
    private final EntityManager entityManager;

    public JpaReservationRepository(ReservationJpaRepository jpa, EntityManager entityManager) {
        this.jpa = jpa;
        this.entityManager = entityManager;
    }

    @Override
    public List<Reservation> findOverlapping(UUID vehicleId, Instant startsAt, Instant endsAt) {
        return jpa.findOverlapping(vehicleId, OCCUPYING, startsAt, endsAt).stream().map(ReservationEntity::toDomain).toList();
    }

    @Override
    public List<Reservation> findOccupyingBetween(Instant startsAt, Instant endsAt) {
        return jpa.findOverlapping(OCCUPYING, startsAt, endsAt).stream().map(ReservationEntity::toDomain).toList();
    }

    @Override
    public List<Reservation> findReservedForVehicle(UUID vehicleId) {
        return jpa.findByVehicleIdAndStatus(vehicleId, Reservation.Status.RESERVED).stream()
                .map(ReservationEntity::toDomain).toList();
    }

    @Override
    public List<Reservation> findForGuest(String guestId) {
        return jpa.findByGuestIdAndStatusInOrderByStartsAtAsc(guestId, OCCUPYING).stream()
                .map(ReservationEntity::toDomain).toList();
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
    public List<Reservation> findReservedInPickupWindow(Instant now) {
        return jpa.findByStatusAndStartsAtLessThanEqualAndExpiresAtGreaterThan(Reservation.Status.RESERVED, now, now).stream()
                .map(ReservationEntity::toDomain).toList();
    }

    @Override
    public void lockVehicle(UUID vehicleId) {
        jpa.lockVehicle(vehicleId);
        entityManager.flush();
        entityManager.clear();
    }

    @Override
    public Reservation insert(Reservation reservation) {
        try {
            return jpa.saveAndFlush(new ReservationEntity(reservation)).toDomain();
        } catch (DataIntegrityViolationException e) {
            String violated = violatedConstraint(e);
            if (NO_OVERLAP.equals(violated)) {
                throw new ReservationConflict("A bicicleta já está reservada nesse período.");
            }
            if (ONE_ACTIVE_PER_GUEST.equals(violated)) {
                throw new ReservationRuleViolation("BR8", "O hóspede já tem uma reserva ou viagem ativa.");
            }
            throw e;
        }
    }

    @Override
    public Optional<Reservation> findActiveForGuest(String guestId) {
        return jpa.findFirstByGuestIdAndStatusIn(guestId, OCCUPYING).map(ReservationEntity::toDomain);
    }

    @Override
    public void update(Reservation reservation) {
        jpa.save(new ReservationEntity(reservation));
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
