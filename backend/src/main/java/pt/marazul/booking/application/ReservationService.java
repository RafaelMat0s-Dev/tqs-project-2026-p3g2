package pt.marazul.booking.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import pt.marazul.booking.domain.Reservation;
import pt.marazul.booking.domain.ReservationConflict;
import pt.marazul.booking.domain.ReservationRuleViolation;
import pt.marazul.booking.domain.Vehicle;
import pt.marazul.booking.domain.VehicleSearch;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class ReservationService {
    private final VehicleRepository vehicles;
    private final ReservationRepository reservations;
    private final DepositPort deposit;
    private final GuestEligibilityPort guests;
    private final BookingTermsPort terms;
    private final Clock clock;

    public ReservationService(VehicleRepository vehicles, ReservationRepository reservations,
                              DepositPort deposit, GuestEligibilityPort guests, BookingTermsPort terms, Clock clock) {
        this.deposit = deposit;
        this.guests = guests;
        this.terms = terms;
        this.clock = clock;
        this.vehicles = vehicles;
        this.reservations = reservations;
    }

    @Transactional
    public Reservation reserveNow(UUID vehicleId, String guestId, String paymentMethod) {
        reservations.lockVehicle(vehicleId);
        BookingTermsPort.BookingTerms current = terms.current();
        Instant start = clock.instant();
        if (!reservations.findOverlapping(vehicleId, start, start.plus(current.maxDuration())).isEmpty()) {
            throw new ReservationConflict("A bicicleta já está reservada nesse período.");
        }
        Vehicle vehicle = vehicles.findById(vehicleId)
                .orElseThrow(() -> new ReservationRuleViolation("BR1", "Veículo inexistente."));
        if (!VehicleSearch.isReservable(vehicle.status(), vehicle.batteryPercentage(), current.minimumBatteryPercentage())) {
            throw new ReservationRuleViolation("BR1", "O veículo não está disponível ou não tem bateria suficiente.");
        }
        Instant now = clock.instant();
        guests.assertCanReserve(guestId, now);
        if (reservations.findActiveForGuest(guestId).isPresent()) {
            throw new ReservationRuleViolation("BR8", "O hóspede já tem uma reserva ativa.");
        }
        Reservation reservation = reservations.insert(Reservation.immediate(UUID.randomUUID(), vehicleId, guestId, now,
                current.pickupWindow(), current.maxDuration(), current.depositCents(), current.contractVersion()));
        String authorizationId;
        try {
            authorizationId = deposit.preAuthorize(guestId, current.depositCents(), paymentMethod);
        } catch (DepositRefused refused) {
            reservations.delete(reservation.id());
            throw new ReservationRuleViolation("BR9", "A pré-autorização da caução foi recusada.");
        }
        Reservation authorized = reservation.withAuthorization(authorizationId);
        boolean compensatedByTransaction = TransactionSynchronizationManager.isSynchronizationActive();
        if (compensatedByTransaction) {
            runAfterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK, () -> deposit.release(authorizationId));
        }
        try {
            reservations.update(authorized);
            vehicles.save(vehicle.withStatus(Vehicle.Status.RESERVED));
        } catch (RuntimeException failure) {
            if (!compensatedByTransaction) {
                deposit.release(authorizationId);
            }
            throw failure;
        }
        return authorized;
    }

    public Optional<Reservation> find(UUID reservationId) {
        return reservations.findById(reservationId);
    }

    public List<Reservation> findReservedStartedBefore(Instant instant) {
        return reservations.findReservedStartedBefore(instant);
    }

    public String vehicleCode(UUID vehicleId) {
        return vehicles.findById(vehicleId).map(Vehicle::code).orElse(null);
    }

    @Transactional
    public void markUnlocked(UUID reservationId) {
        Reservation reservation = lockedReserved(reservationId);
        reservations.update(reservation.withStatus(Reservation.Status.CONVERTED));
        changeVehicleStatus(reservation.vehicleId(), Vehicle.Status.IN_USE);
    }

    @Transactional
    public void expire(UUID reservationId) {
        Reservation reservation = lockedReserved(reservationId);
        reservations.update(reservation.withStatus(Reservation.Status.EXPIRED));
        changeVehicleStatus(reservation.vehicleId(), Vehicle.Status.AVAILABLE);
        String authorizationId = reservation.paymentAuthorizationId();
        if (authorizationId != null) {
            if (TransactionSynchronizationManager.isSynchronizationActive()) {
                runAfterCompletion(TransactionSynchronization.STATUS_COMMITTED, () -> deposit.release(authorizationId));
            } else {
                deposit.release(authorizationId);
            }
        }
    }

    private void runAfterCompletion(int onStatus, Runnable action) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == onStatus) {
                    action.run();
                }
            }
        });
    }

    private Reservation lockedReserved(UUID reservationId) {
        Reservation seen = reserved(reservationId);
        reservations.lockVehicle(seen.vehicleId());
        return reserved(reservationId);
    }

    private Reservation reserved(UUID reservationId) {
        return reservations.findById(reservationId)
                .filter(r -> r.status() == Reservation.Status.RESERVED)
                .orElseThrow(() -> new IllegalStateException("A reserva " + reservationId + " não está ativa."));
    }

    private void changeVehicleStatus(UUID vehicleId, Vehicle.Status status) {
        vehicles.findById(vehicleId).ifPresent(vehicle -> vehicles.save(vehicle.withStatus(status)));
    }
}
