package pt.marazul.booking.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import pt.marazul.booking.domain.Reservation;
import pt.marazul.booking.domain.ReservationConflict;
import pt.marazul.booking.domain.ReservationLifecycleConflict;
import pt.marazul.booking.domain.ReservationPeriod;
import pt.marazul.booking.domain.ReservationRuleViolation;
import pt.marazul.booking.domain.ReservationStartNotInFuture;
import pt.marazul.booking.domain.Vehicle;
import pt.marazul.booking.domain.VehicleSearch;
import pt.marazul.shared.domain.BusinessRuleViolation;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

@Service
public class ReservationService {
    private static final Logger log = LoggerFactory.getLogger(ReservationService.class);
    private static final String VEHICLE_RULE = "BR1";
    private static final String GUEST_RULE = "BR8";
    private static final String DEPOSIT_RULE = "BR9";
    private static final String CONFLICT_MESSAGE = "A bicicleta já está reservada nesse período.";

    private final VehicleRepository vehicles;
    private final ReservationRepository reservations;
    private final DepositPort deposit;
    private final GuestEligibilityPort guests;
    private final BookingTermsPort terms;
    private final ReservationActivationService activation;
    private final BookingMetrics metrics;
    private final Clock clock;

    public ReservationService(VehicleRepository vehicles, ReservationRepository reservations,
                              DepositPort deposit, GuestEligibilityPort guests, BookingTermsPort terms,
                              ReservationActivationService activation, BookingMetrics metrics, Clock clock) {
        this.deposit = deposit;
        this.guests = guests;
        this.terms = terms;
        this.activation = activation;
        this.metrics = metrics;
        this.clock = clock;
        this.vehicles = vehicles;
        this.reservations = reservations;
    }

    @Transactional
    public Reservation reserveNow(UUID vehicleId, String guestId, String paymentMethod) {
        return counted(BookingMetrics.Kind.IMMEDIATE, () -> doReserveNow(vehicleId, guestId, paymentMethod));
    }

    @Transactional
    public Reservation reserveScheduled(UUID vehicleId, String guestId, Instant startsAt, String paymentMethod) {
        return counted(BookingMetrics.Kind.SCHEDULED, () -> doReserveScheduled(vehicleId, guestId, startsAt, paymentMethod));
    }

    @Transactional
    public Reservation cancel(UUID reservationId, String guestId) {
        Reservation seen = reservations.findById(reservationId).orElseThrow(ReservationNotFound::new);
        reservations.lockVehicle(seen.vehicleId());
        Reservation reservation = reservations.findById(reservationId).orElseThrow(ReservationNotFound::new);
        Instant now = clock.instant();
        Reservation cancelled;
        try {
            cancelled = reservation.cancelBy(guestId, now);
        } catch (ReservationLifecycleConflict conflict) {
            metrics.rejected(BookingMetrics.Kind.SCHEDULED, conflict.rule());
            throw conflict;
        }
        reservations.update(cancelled);
        if (reservation.holdsVehicleAt(now)) {
            freeHeldVehicle(reservation.vehicleId());
        }
        releaseAfterCommit(cancelled.paymentAuthorizationId());
        metrics.cancelled();
        log.atInfo().addKeyValue("reservationId", cancelled.id()).addKeyValue("vehicleId", cancelled.vehicleId())
                .log("Reserva cancelada");
        return cancelled;
    }

    @Transactional
    public List<Reservation> cancelForMaintenance(UUID vehicleId) {
        reservations.lockVehicle(vehicleId);
        Instant now = clock.instant();
        List<Reservation> cancelled = reservations.findReservedForVehicle(vehicleId).stream()
                .map(reservation -> reservation.cancelBySystem(now))
                .toList();
        for (Reservation reservation : cancelled) {
            reservations.update(reservation);
            releaseAfterCommit(reservation.paymentAuthorizationId());
            metrics.cancelled();
            log.atInfo().addKeyValue("reservationId", reservation.id()).addKeyValue("vehicleId", vehicleId)
                    .log("Reserva cancelada por manutenção");
        }
        return cancelled;
    }

    public List<Reservation> mine(String guestId) {
        return reservations.findForGuest(guestId);
    }

    public Optional<Reservation> find(UUID reservationId) {
        return reservations.findById(reservationId);
    }

    public List<Reservation> findReservedStartedBefore(Instant instant) {
        return reservations.findReservedStartedBefore(instant);
    }

    public Optional<Vehicle> findVehicle(UUID vehicleId) {
        return vehicles.findById(vehicleId);
    }

    @Transactional
    public void markUnlocked(UUID reservationId) {
        Reservation reservation = lockedReserved(reservationId,
                () -> new ReservationLifecycleConflict("Esta reserva já não está ativa e não pode ser levantada."));
        activation.activate(reservation);
        assertVehicleHeldForPickup(reservation.vehicleId());
        reservations.update(reservation.withStatus(Reservation.Status.CONVERTED));
        changeVehicleStatus(reservation.vehicleId(), Vehicle.Status.IN_USE);
    }

    @Transactional
    public void expire(UUID reservationId) {
        Reservation reservation = lockedReserved(reservationId,
                () -> new IllegalStateException("A reserva " + reservationId + " não está ativa."));
        reservations.update(reservation.withStatus(Reservation.Status.EXPIRED));
        changeVehicleStatus(reservation.vehicleId(), Vehicle.Status.AVAILABLE);
        releaseAfterCommit(reservation.paymentAuthorizationId());
    }

    @Transactional
    public void complete(UUID reservationId) {
        Reservation reservation = reservations.findById(reservationId).orElseThrow(ReservationNotFound::new);
        if (reservation.status() != Reservation.Status.COMPLETED) {
            reservations.update(reservation.complete());
        }
    }

    private Reservation counted(BookingMetrics.Kind kind, Supplier<Reservation> attempt) {
        try {
            Reservation reservation = attempt.get();
            metrics.accepted(kind);
            log.atInfo().addKeyValue("reservationId", reservation.id()).addKeyValue("vehicleId", reservation.vehicleId())
                    .addKeyValue("kind", kind).log("Reserva aceite");
            return reservation;
        } catch (BusinessRuleViolation violation) {
            metrics.rejected(kind, violation.rule());
            log.atInfo().addKeyValue("rule", violation.rule()).addKeyValue("kind", kind).log("Reserva recusada");
            throw violation;
        }
    }

    private Reservation doReserveNow(UUID vehicleId, String guestId, String paymentMethod) {
        reservations.lockVehicle(vehicleId);
        BookingTermsPort.BookingTerms current = terms.current();
        Instant now = clock.instant();
        assertCalendarFree(vehicleId, new ReservationPeriod(now, now.plus(current.maxDuration())));
        Vehicle vehicle = existingVehicle(vehicleId);
        if (!VehicleSearch.isReservable(vehicle.status(), vehicle.batteryPercentage(), current.minimumBatteryPercentage())) {
            throw new ReservationRuleViolation(VEHICLE_RULE, "O veículo não está disponível ou não tem bateria suficiente.");
        }
        guests.assertCanReserve(guestId, now);
        assertGuestHasNoActiveReservation(guestId);
        Reservation draft = Reservation.immediate(UUID.randomUUID(), vehicleId, guestId, now, current.pickupWindow(),
                current.maxDuration(), current.depositCents(), current.contractVersion());
        return place(draft, paymentMethod, () -> vehicles.save(vehicle.withStatus(Vehicle.Status.RESERVED)));
    }

    private Reservation doReserveScheduled(UUID vehicleId, String guestId, Instant startsAt, String paymentMethod) {
        reservations.lockVehicle(vehicleId);
        BookingTermsPort.BookingTerms current = terms.current();
        if (!startsAt.isAfter(clock.instant())) {
            throw new ReservationStartNotInFuture();
        }
        assertCalendarFree(vehicleId, ReservationPeriod.starting(startsAt, current.maxDuration()));
        Vehicle vehicle = existingVehicle(vehicleId);
        if (!vehicle.inService()) {
            throw new ReservationRuleViolation(VEHICLE_RULE, "O veículo não está em serviço.");
        }
        guests.assertCanReserve(guestId, startsAt);
        assertGuestHasNoActiveReservation(guestId);
        Reservation draft = Reservation.scheduled(UUID.randomUUID(), vehicleId, guestId, startsAt, current.pickupWindow(),
                current.maxDuration(), current.depositCents(), current.contractVersion());
        return place(draft, paymentMethod, () -> { });
    }

    private void assertCalendarFree(UUID vehicleId, ReservationPeriod period) {
        if (!reservations.findOverlapping(vehicleId, period.startsAt(), period.endsAt()).isEmpty()) {
            throw new ReservationConflict(CONFLICT_MESSAGE);
        }
    }

    private Vehicle existingVehicle(UUID vehicleId) {
        return vehicles.findById(vehicleId)
                .orElseThrow(() -> new ReservationRuleViolation(VEHICLE_RULE, "Veículo inexistente."));
    }

    private void assertGuestHasNoActiveReservation(String guestId) {
        if (reservations.findActiveForGuest(guestId).isPresent()) {
            throw new ReservationRuleViolation(GUEST_RULE, "O hóspede já tem uma reserva ativa.");
        }
    }

    private Reservation place(Reservation draft, String paymentMethod, Runnable afterPlacement) {
        Reservation reservation = reservations.insert(draft);
        String authorizationId;
        try {
            authorizationId = deposit.preAuthorize(draft.guestId(), draft.depositCents(), paymentMethod);
        } catch (DepositRefused refused) {
            reservations.delete(reservation.id());
            throw new ReservationRuleViolation(DEPOSIT_RULE, "A pré-autorização da caução foi recusada.");
        }
        Reservation authorized = reservation.withAuthorization(authorizationId);
        boolean compensatedByTransaction = TransactionSynchronizationManager.isSynchronizationActive();
        if (compensatedByTransaction) {
            runAfterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK, () -> deposit.release(authorizationId));
        }
        try {
            reservations.update(authorized);
            afterPlacement.run();
        } catch (RuntimeException failure) {
            if (!compensatedByTransaction) {
                deposit.release(authorizationId);
            }
            throw failure;
        }
        return authorized;
    }

    private void releaseAfterCommit(String authorizationId) {
        if (authorizationId == null) {
            return;
        }
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            runAfterCompletion(TransactionSynchronization.STATUS_COMMITTED, () -> deposit.release(authorizationId));
        } else {
            deposit.release(authorizationId);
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

    private Reservation lockedReserved(UUID reservationId, Supplier<RuntimeException> inactive) {
        Reservation seen = reserved(reservationId, inactive);
        reservations.lockVehicle(seen.vehicleId());
        return reserved(reservationId, inactive);
    }

    private Reservation reserved(UUID reservationId, Supplier<RuntimeException> inactive) {
        return reservations.findById(reservationId)
                .filter(r -> r.status() == Reservation.Status.RESERVED)
                .orElseThrow(inactive);
    }

    private void assertVehicleHeldForPickup(UUID vehicleId) {
        vehicles.findById(vehicleId).filter(vehicle -> vehicle.status() != Vehicle.Status.RESERVED).ifPresent(vehicle -> {
            throw new ReservationRuleViolation(VEHICLE_RULE, "A bicicleta ainda não está disponível para levantar.");
        });
    }

    private void freeHeldVehicle(UUID vehicleId) {
        vehicles.findById(vehicleId).filter(vehicle -> vehicle.status() == Vehicle.Status.RESERVED)
                .ifPresent(vehicle -> vehicles.save(vehicle.withStatus(Vehicle.Status.AVAILABLE)));
    }

    private void changeVehicleStatus(UUID vehicleId, Vehicle.Status status) {
        vehicles.findById(vehicleId).ifPresent(vehicle -> vehicles.save(vehicle.withStatus(status)));
    }
}
