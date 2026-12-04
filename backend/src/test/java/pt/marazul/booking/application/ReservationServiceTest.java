package pt.marazul.booking.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import pt.marazul.booking.domain.ReservationRuleViolation;
import pt.marazul.shared.domain.BusinessRuleConflict;
import pt.marazul.booking.domain.Vehicle;
import pt.marazul.booking.infrastructure.InMemoryReservationRepository;
import pt.marazul.booking.infrastructure.InMemoryVehicleRepository;
import pt.marazul.booking.infrastructure.ContractMinimumBatteryAdapter;
import pt.marazul.support.FixedContractFacade;

import pt.marazul.booking.domain.Reservation;
import pt.marazul.booking.application.BookingTermsPort.BookingTerms;
import org.junit.jupiter.params.provider.EnumSource;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThat;

class ReservationServiceTest {
    private final VehicleRepository vehicles = new InMemoryVehicleRepository();
    private final ReservationRepository reservations = new InMemoryReservationRepository();
    private ReservationService service;
    private UUID vehicleId;

    private static final Instant NOW = Instant.parse("2026-11-20T09:00:00Z");
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
    private final DepositPort deposit = mock(DepositPort.class);
    private final GuestEligibilityPort eligibility = mock(GuestEligibilityPort.class);
    private BookingTerms terms = new BookingTerms(25, Duration.ofMinutes(15), Duration.ofMinutes(240), 2500, 1);

    private ReservationService serviceWithTerms() {
        return new ReservationService(vehicles, reservations, () -> terms.minimumBatteryPercentage(),
                deposit, eligibility, () -> terms, clock);
    }

    @BeforeEach
    void setUp() {
        service = new ReservationService(vehicles, reservations, new ContractMinimumBatteryAdapter(new FixedContractFacade()),
                deposit, eligibility, () -> terms, clock);
        vehicleId = UUID.randomUUID();
        vehicles.save(new Vehicle(vehicleId, "B-17", "hotel-alvina-mar", "E_BIKE", 25, Vehicle.Status.AVAILABLE));
    }

    @ParameterizedTest(name = "mínimo {0} % do contrato, bateria {1} %: aceite = {2}")
    @CsvSource({"40, 39, false", "40, 40, true", "0, 0, true", "100, 99, false", "100, 100, true"})
    void minimumBatteryComesFromTheTerms(int minimum, int battery, boolean accepted) {
        terms = new BookingTerms(minimum, Duration.ofMinutes(15), Duration.ofMinutes(240), 2500, 1);
        service = serviceWithTerms();
        givenVehicle(battery, Vehicle.Status.AVAILABLE);
        when(deposit.preAuthorize(any(), org.mockito.ArgumentMatchers.anyLong(), any())).thenReturn("sim_1");

        if (accepted) {
            assertThat(service.reserveNow(vehicleId, "marta", "tok_visa").vehicleId()).isEqualTo(vehicleId);
        } else {
            assertRule(() -> service.reserveNow(vehicleId, "marta", "tok_visa"), "BR1");
        }
    }

    // --- reserva imediata (US-E6-02) ---

    private void givenVehicle(int battery, Vehicle.Status status) {
        vehicles.save(new Vehicle(vehicleId, "B-17", "hotel-alvina-mar", "E_BIKE", battery, status));
    }

    private void assertRule(Runnable call, String rule) {
        assertThatThrownBy(call::run).isInstanceOfSatisfying(pt.marazul.shared.domain.BusinessRuleViolation.class,
                e -> assertThat(e.rule()).isEqualTo(rule));
    }

    @Test
    void reservesNowAndKeepsAuthorizationWithWindowAndDurationFromTheTerms() {
        service = serviceWithTerms();
        when(deposit.preAuthorize("marta", 2500, "tok_visa")).thenReturn("sim_1");

        Reservation r = service.reserveNow(vehicleId, "marta", "tok_visa");

        assertThat(r.status()).isEqualTo(Reservation.Status.RESERVED);
        assertThat(r.startsAt()).isEqualTo(NOW);
        assertThat(r.expiresAt()).isEqualTo(Instant.parse("2026-11-20T09:15:00Z"));
        assertThat(r.endsAt()).isEqualTo(Instant.parse("2026-11-20T13:00:00Z"));
        assertThat(r.depositCents()).isEqualTo(2500);
        assertThat(r.paymentAuthorizationId()).isEqualTo("sim_1");
        assertThat(reservations.findActiveForGuest("marta")).hasValueSatisfying(a -> assertThat(a.paymentAuthorizationId()).isEqualTo("sim_1"));
        assertThat(vehicles.findById(vehicleId).orElseThrow().status()).isEqualTo(Vehicle.Status.RESERVED);
        verify(deposit, org.mockito.Mockito.times(1)).preAuthorize("marta", 2500, "tok_visa");
    }

    @Test
    void windowAndDurationAreNotHardCodedInTheService() {
        terms = new BookingTerms(25, Duration.ofMinutes(10), Duration.ofMinutes(60), 1000, 2);
        service = serviceWithTerms();
        when(deposit.preAuthorize("marta", 1000, "tok_visa")).thenReturn("sim_1");

        Reservation r = service.reserveNow(vehicleId, "marta", "tok_visa");

        assertThat(r.expiresAt()).isEqualTo(Instant.parse("2026-11-20T09:10:00Z"));
        assertThat(r.endsAt()).isEqualTo(Instant.parse("2026-11-20T10:00:00Z"));
        assertThat(r.depositCents()).isEqualTo(1000);
        assertThat(r.contractVersion()).isEqualTo(2);
    }

    @ParameterizedTest(name = "bateria {0} %: aceite = {1}")
    @CsvSource({"24, false", "25, true"})
    void br1BatteryBoundaryComesFromTheTerms(int battery, boolean accepted) {
        service = serviceWithTerms();
        givenVehicle(battery, Vehicle.Status.AVAILABLE);
        when(deposit.preAuthorize(any(), org.mockito.ArgumentMatchers.anyLong(), any())).thenReturn("sim_1");

        if (accepted) {
            assertThat(service.reserveNow(vehicleId, "marta", "tok_visa").status()).isEqualTo(Reservation.Status.RESERVED);
        } else {
            assertRule(() -> service.reserveNow(vehicleId, "marta", "tok_visa"), "BR1");
            verify(deposit, never()).preAuthorize(any(), org.mockito.ArgumentMatchers.anyLong(), any());
        }
    }

    @ParameterizedTest
    @EnumSource(value = Vehicle.Status.class, names = "AVAILABLE", mode = EnumSource.Mode.EXCLUDE)
    void br1RejectsAnyStatusOtherThanAvailable(Vehicle.Status status) {
        service = serviceWithTerms();
        givenVehicle(80, status);

        assertRule(() -> service.reserveNow(vehicleId, "marta", "tok_visa"), "BR1");
        verify(deposit, never()).preAuthorize(any(), org.mockito.ArgumentMatchers.anyLong(), any());
    }

    @Test
    void br1RejectsAnUnknownVehicle() {
        service = serviceWithTerms();

        assertRule(() -> service.reserveNow(UUID.randomUUID(), "marta", "tok_visa"), "BR1");
        verify(deposit, never()).preAuthorize(any(), org.mockito.ArgumentMatchers.anyLong(), any());
    }

    @Test
    void br8RejectsAGuestWithAnActiveReservationBeforePreAuthorizing() {
        service = serviceWithTerms();
        when(deposit.preAuthorize(any(), org.mockito.ArgumentMatchers.anyLong(), any())).thenReturn("sim_1");
        service.reserveNow(vehicleId, "marta", "tok_visa");
        UUID other = UUID.randomUUID();
        vehicles.save(new Vehicle(other, "B-18", "hotel-alvina-mar", "E_BIKE", 80, Vehicle.Status.AVAILABLE));

        assertRule(() -> service.reserveNow(other, "marta", "tok_visa"), "BR8");
        verify(deposit, org.mockito.Mockito.times(1)).preAuthorize(any(), org.mockito.ArgumentMatchers.anyLong(), any());
    }

    @Test
    void br14IsPropagatedWithTheClockInstantAndNeverPreAuthorizes() {
        service = serviceWithTerms();
        org.mockito.Mockito.doThrow(new ReservationRuleViolation("BR14", "Menor sem autorização."))
                .when(eligibility).assertCanReserve("duarte", NOW);

        assertRule(() -> service.reserveNow(vehicleId, "duarte", "tok_visa"), "BR14");
        verify(eligibility).assertCanReserve("duarte", NOW);
        verify(deposit, never()).preAuthorize(any(), org.mockito.ArgumentMatchers.anyLong(), any());
    }

    @Test
    void br7ConflictOnInsertIsA409AndNeverPreAuthorizes() {
        ReservationRepository conflicting = new InMemoryReservationRepository() {
            @Override
            public Reservation insert(Reservation reservation) {
                throw new pt.marazul.booking.domain.ReservationConflict("O veículo já foi reservado.");
            }
        };
        service = new ReservationService(vehicles, conflicting, () -> 25, deposit, eligibility, () -> terms, clock);

        assertThatThrownBy(() -> service.reserveNow(vehicleId, "rui", "tok_visa"))
                .isInstanceOfSatisfying(BusinessRuleConflict.class, e -> assertThat(e.rule()).isEqualTo("BR7"));
        verify(deposit, never()).preAuthorize(any(), org.mockito.ArgumentMatchers.anyLong(), any());
    }

    @Test
    void br9DeclinedDepositLeavesNoReservationAndTheVehicleAvailable() {
        service = serviceWithTerms();
        when(deposit.preAuthorize("marta", 2500, "tok_chargeDeclined")).thenThrow(new DepositRefused("recusado"));

        assertRule(() -> service.reserveNow(vehicleId, "marta", "tok_chargeDeclined"), "BR9");
        assertThat(reservations.findActiveForGuest("marta")).isEmpty();
        assertThat(vehicles.findById(vehicleId).orElseThrow().status()).isEqualTo(Vehicle.Status.AVAILABLE);
    }

    // --- D7: sobreposição ativa (BR7) antes da BR1 ---

    @Test
    void br7ActiveOverlappingReservationOnAReservedVehicleIsA409BeforeBr1AndNeverPreAuthorizes() {
        service = serviceWithTerms();
        givenVehicle(80, Vehicle.Status.RESERVED);
        reservations.insert(new Reservation(UUID.randomUUID(), vehicleId, "rui", NOW.minusSeconds(60), NOW.plusSeconds(840),
                NOW.plusSeconds(14340), Reservation.Status.RESERVED, 2500, "sim_1", 1));

        assertThatThrownBy(() -> service.reserveNow(vehicleId, "marta", "tok_visa"))
                .isInstanceOfSatisfying(BusinessRuleConflict.class, e -> assertThat(e.rule()).isEqualTo("BR7"));
        verify(deposit, never()).preAuthorize(any(), org.mockito.ArgumentMatchers.anyLong(), any());
    }

    @Test
    void reserveNowTakesTheVehicleLockBeforeAnyReadOrWrite() {
        ReservationRepository spyReservations = org.mockito.Mockito.spy(new InMemoryReservationRepository());
        VehicleRepository spyVehicles = org.mockito.Mockito.spy(vehicles);
        service = new ReservationService(spyVehicles, spyReservations, () -> 25, deposit, eligibility, () -> terms, clock);
        givenVehicle(80, Vehicle.Status.AVAILABLE);
        when(deposit.preAuthorize(any(), org.mockito.ArgumentMatchers.anyLong(), any())).thenReturn("sim_1");

        service.reserveNow(vehicleId, "marta", "tok_visa");

        org.mockito.InOrder order = org.mockito.Mockito.inOrder(spyReservations, spyVehicles);
        order.verify(spyReservations).lockVehicle(vehicleId);
        order.verify(spyReservations).findOverlapping(any(), any(), any());
        order.verify(spyVehicles).findById(vehicleId);
        order.verify(spyReservations).findActiveForGuest("marta");
        order.verify(spyReservations).insert(any());
    }

    @Test
    void br7WinnerCommittingWhileTheLoserWaitsForTheLockIsA409NotBr1() {
        ReservationRepository winnerCommitsOnLock = new InMemoryReservationRepository() {
            @Override
            public void lockVehicle(UUID id) {
                super.insert(new Reservation(UUID.randomUUID(), id, "rui", NOW.minusSeconds(1), NOW.plusSeconds(899),
                        NOW.plusSeconds(14399), Reservation.Status.RESERVED, 2500, "sim_0", 1));
                vehicles.save(new Vehicle(id, "B-17", "hotel-alvina-mar", "E_BIKE", 80, Vehicle.Status.RESERVED));
            }
        };
        service = new ReservationService(vehicles, winnerCommitsOnLock, () -> 25, deposit, eligibility, () -> terms, clock);
        givenVehicle(80, Vehicle.Status.AVAILABLE);

        assertThatThrownBy(() -> service.reserveNow(vehicleId, "marta", "tok_visa"))
                .isInstanceOfSatisfying(BusinessRuleConflict.class, e -> assertThat(e.rule()).isEqualTo("BR7"));
        verify(deposit, never()).preAuthorize(any(), org.mockito.ArgumentMatchers.anyLong(), any());
    }

    // --- compensação da caução (D6): libertar se a transação não chegar ao commit ---

    private ReservationService serviceWhoseFleetFailsOnReserve() {
        VehicleRepository failing = new InMemoryVehicleRepository() {
            @Override
            public void save(Vehicle vehicle) {
                if (vehicle.status() == Vehicle.Status.RESERVED) {
                    throw new IllegalStateException("frota indisponível");
                }
                super.save(vehicle);
            }
        };
        failing.save(new Vehicle(vehicleId, "B-17", "hotel-alvina-mar", "E_BIKE", 80, Vehicle.Status.AVAILABLE));
        return new ReservationService(failing, reservations, () -> 25, deposit, eligibility, () -> terms, clock);
    }

    private void completeSynchronizations(int status) {
        org.springframework.transaction.support.TransactionSynchronizationManager.getSynchronizations()
                .forEach(s -> s.afterCompletion(status));
    }

    @Test
    void depositIsReleasedOnceWhenTheFleetFailsAfterPreAuthorizationAndTheTransactionRollsBack() {
        service = serviceWhoseFleetFailsOnReserve();
        when(deposit.preAuthorize("marta", 2500, "tok_visa")).thenReturn("sim_1");
        org.springframework.transaction.support.TransactionSynchronizationManager.initSynchronization();
        try {
            assertThatThrownBy(() -> service.reserveNow(vehicleId, "marta", "tok_visa"))
                    .isInstanceOf(IllegalStateException.class).hasMessage("frota indisponível");
            completeSynchronizations(org.springframework.transaction.support.TransactionSynchronization.STATUS_ROLLED_BACK);
        } finally {
            org.springframework.transaction.support.TransactionSynchronizationManager.clearSynchronization();
        }

        verify(deposit, org.mockito.Mockito.times(1)).release("sim_1");
    }

    @Test
    void depositIsKeptWhenTheTransactionCommits() {
        service = serviceWithTerms();
        when(deposit.preAuthorize("marta", 2500, "tok_visa")).thenReturn("sim_1");
        org.springframework.transaction.support.TransactionSynchronizationManager.initSynchronization();
        try {
            service.reserveNow(vehicleId, "marta", "tok_visa");
            completeSynchronizations(org.springframework.transaction.support.TransactionSynchronization.STATUS_COMMITTED);
        } finally {
            org.springframework.transaction.support.TransactionSynchronizationManager.clearSynchronization();
        }

        verify(deposit, never()).release(any());
    }

    // --- achado 1: expire e markUnlocked bloqueiam a bicicleta e releem a reserva ---

    enum Transition { EXPIRE, UNLOCK }

    private final java.util.List<String> events = new java.util.ArrayList<>();

    private UUID reserveThenUse(ReservationRepository repository) {
        service = new ReservationService(vehicles, repository, () -> 25, deposit, eligibility, () -> terms, clock);
        when(deposit.preAuthorize("marta", 2500, "tok_visa")).thenReturn("sim_1");
        UUID id = service.reserveNow(vehicleId, "marta", "tok_visa").id();
        org.mockito.Mockito.clearInvocations(deposit);
        return id;
    }

    private void run(Transition transition, UUID id) {
        if (transition == Transition.EXPIRE) {
            service.expire(id);
        } else {
            service.markUnlocked(id);
        }
    }

    @ParameterizedTest
    @EnumSource(Transition.class)
    void expireAndMarkUnlockedReadLockReReadThenWrite(Transition transition) {
        UUID id = reserveThenUse(new InMemoryReservationRepository() {
            @Override
            public java.util.Optional<Reservation> findById(UUID reservationId) {
                events.add("find");
                return super.findById(reservationId);
            }

            @Override
            public void lockVehicle(UUID vehicle) {
                events.add("lock");
                super.lockVehicle(vehicle);
            }

            @Override
            public void update(Reservation reservation) {
                events.add("update");
                super.update(reservation);
            }
        });
        events.clear();

        run(transition, id);

        assertThat(events).containsExactly("find", "lock", "find", "update");
    }

    @ParameterizedTest(name = "{0}: outra transação já mudou a reserva para {1} enquanto esperava o bloqueio")
    @CsvSource({"EXPIRE, CONVERTED", "UNLOCK, EXPIRED"})
    void aReservationChangedWhileWaitingForTheLockFailsAndTouchesNothing(Transition transition, Reservation.Status other) {
        java.util.concurrent.atomic.AtomicBoolean armed = new java.util.concurrent.atomic.AtomicBoolean();
        InMemoryReservationRepository raced = new InMemoryReservationRepository() {
            @Override
            public void lockVehicle(UUID vehicle) {
                if (armed.get()) {
                    findActiveForGuest("marta").ifPresent(r -> update(r.withStatus(other)));
                }
            }
        };
        UUID id = reserveThenUse(raced);
        armed.set(true);

        assertThatThrownBy(() -> run(transition, id)).isInstanceOf(IllegalStateException.class);

        verify(deposit, never()).release(any());
        assertThat(vehicles.findById(vehicleId).orElseThrow().status()).isEqualTo(Vehicle.Status.RESERVED);
        assertThat(raced.findById(id)).hasValueSatisfying(r -> assertThat(r.status()).isEqualTo(other));
    }

    // --- achado 2: a caução só é libertada depois do commit ---

    private void completeAfterCommitOrRollback(int status) {
        var synchronizations = org.springframework.transaction.support.TransactionSynchronizationManager.getSynchronizations();
        if (status == org.springframework.transaction.support.TransactionSynchronization.STATUS_COMMITTED) {
            synchronizations.forEach(org.springframework.transaction.support.TransactionSynchronization::afterCommit);
        }
        synchronizations.forEach(s -> s.afterCompletion(status));
    }

    @Test
    void expireWithoutATransactionReleasesTheDepositImmediatelyOnce() {
        UUID id = reserveThenUse(new InMemoryReservationRepository());

        service.expire(id);

        verify(deposit, org.mockito.Mockito.times(1)).release("sim_1");
    }

    @Test
    void expireInATransactionReleasesTheDepositOnlyAfterTheCommit() {
        UUID id = reserveThenUse(new InMemoryReservationRepository());
        org.springframework.transaction.support.TransactionSynchronizationManager.initSynchronization();
        try {
            service.expire(id);
            verify(deposit, never()).release(any());

            completeAfterCommitOrRollback(org.springframework.transaction.support.TransactionSynchronization.STATUS_COMMITTED);
        } finally {
            org.springframework.transaction.support.TransactionSynchronizationManager.clearSynchronization();
        }

        verify(deposit, org.mockito.Mockito.times(1)).release("sim_1");
    }

    @Test
    void expireInATransactionThatRollsBackNeverReleasesTheDeposit() {
        UUID id = reserveThenUse(new InMemoryReservationRepository());
        org.springframework.transaction.support.TransactionSynchronizationManager.initSynchronization();
        try {
            service.expire(id);
            completeAfterCommitOrRollback(org.springframework.transaction.support.TransactionSynchronization.STATUS_ROLLED_BACK);
        } finally {
            org.springframework.transaction.support.TransactionSynchronizationManager.clearSynchronization();
        }

        verify(deposit, never()).release(any());
    }
}
