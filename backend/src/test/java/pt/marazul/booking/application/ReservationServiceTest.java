package pt.marazul.booking.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import pt.marazul.booking.domain.NotReservationOwner;
import pt.marazul.booking.domain.ReservationRuleViolation;
import pt.marazul.booking.domain.ReservationStartNotInFuture;
import pt.marazul.support.ReservationFixtures;
import pt.marazul.shared.domain.BusinessRuleConflict;
import pt.marazul.booking.domain.Vehicle;
import pt.marazul.booking.infrastructure.InMemoryReservationRepository;
import pt.marazul.booking.infrastructure.InMemoryVehicleRepository;

import pt.marazul.booking.domain.Reservation;
import pt.marazul.booking.application.BookingTermsPort.BookingTerms;
import org.junit.jupiter.params.provider.EnumSource;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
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
    private static final Instant TOMORROW_10H = Instant.parse("2026-11-21T10:00:00Z");
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
    private final DepositPort deposit = mock(DepositPort.class);
    private final GuestEligibilityPort eligibility = mock(GuestEligibilityPort.class);
    private final BookingMetrics metrics = mock(BookingMetrics.class);
    private BookingTerms terms = new BookingTerms(25, Duration.ofMinutes(15), Duration.ofMinutes(240), 2500, 1);

    private ReservationService serviceWith(VehicleRepository vehicleRepository, ReservationRepository reservationRepository) {
        return new ReservationService(vehicleRepository, reservationRepository, deposit, eligibility, () -> terms,
                new ReservationActivationService(reservationRepository, vehicleRepository, metrics), metrics, clock);
    }

    private ReservationService serviceWithTerms() {
        return serviceWith(vehicles, reservations);
    }

    @BeforeEach
    void setUp() {
        service = serviceWith(vehicles, reservations);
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
        service = serviceWith(vehicles, conflicting);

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
        service = serviceWith(spyVehicles, spyReservations);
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
        service = serviceWith(vehicles, winnerCommitsOnLock);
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
        return serviceWith(failing, reservations);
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
        service = serviceWith(vehicles, repository);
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
    @CsvSource({"EXPIRE, CONVERTED", "UNLOCK, EXPIRED", "UNLOCK, CANCELLED"})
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

        assertThatThrownBy(() -> run(transition, id)).isInstanceOf(transition == Transition.UNLOCK
                ? pt.marazul.shared.domain.BusinessRuleConflict.class : IllegalStateException.class);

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


    private Reservation existingScheduled(String guest, Instant start) {
        UUID otherVehicle = vehicleId;
        return ReservationFixtures.stored(reservations, Reservation.scheduled(UUID.randomUUID(), otherVehicle, guest, start, terms.pickupWindow(),
                terms.maxDuration(), 2500, 1).withAuthorization("sim_" + guest));
    }

    @Test
    void reservesForAPeriodWithTheWindowAndDurationFromTheTermsAndKeepsTheVehicleAvailable() {
        when(deposit.preAuthorize("marta", 2500, "tok_visa")).thenReturn("sim_1");

        Reservation r = service.reserveScheduled(vehicleId, "marta", TOMORROW_10H, "tok_visa");

        assertThat(r.status()).isEqualTo(Reservation.Status.RESERVED);
        assertThat(r.startsAt()).isEqualTo(TOMORROW_10H);
        assertThat(r.expiresAt()).isEqualTo(TOMORROW_10H.plus(Duration.ofMinutes(15)));
        assertThat(r.endsAt()).isEqualTo(TOMORROW_10H.plus(Duration.ofMinutes(240)));
        assertThat(r.paymentAuthorizationId()).isEqualTo("sim_1");
        assertThat(r.contractVersion()).isEqualTo(1);
        assertThat(vehicles.findById(vehicleId).orElseThrow().status()).isEqualTo(Vehicle.Status.AVAILABLE);
        verify(eligibility).assertCanReserve("marta", TOMORROW_10H);
        verify(metrics).accepted(BookingMetrics.Kind.SCHEDULED);
    }

    @ParameterizedTest(name = "início {0} s depois de agora: aceite = {1}")
    @CsvSource({"-1, false", "0, false", "1, true"})
    void theStartMustBeStrictlyInTheFuture(long offsetSeconds, boolean accepted) {
        when(deposit.preAuthorize(any(), org.mockito.ArgumentMatchers.anyLong(), any())).thenReturn("sim_1");
        Instant start = NOW.plusSeconds(offsetSeconds);

        if (accepted) {
            assertThat(service.reserveScheduled(vehicleId, "marta", start, "tok_visa").startsAt()).isEqualTo(start);
        } else {
            assertThatThrownBy(() -> service.reserveScheduled(vehicleId, "marta", start, "tok_visa"))
                    .isInstanceOf(ReservationStartNotInFuture.class)
                    .hasMessage("A hora de início tem de ser no futuro.");
            verify(deposit, never()).preAuthorize(any(), org.mockito.ArgumentMatchers.anyLong(), any());
        }
    }

    @ParameterizedTest(name = "duração máxima {0} min, candidato {1} min depois do início: reservada = {2}")
    @CsvSource({
            "240, 239, false", "240, 240, true", "240, -240, true", "240, -239, false", "240, 0, false",
            "30, 29, false", "30, 30, true", "480, 479, false", "480, 480, true"
    })
    void br7BoundariesFollowTheMaximumDurationOfTheContract(int maxMinutes, int candidateOffsetMinutes, boolean accepted) {
        terms = new BookingTerms(25, Duration.ofMinutes(15), Duration.ofMinutes(maxMinutes), 2500, 1);
        service = serviceWithTerms();
        when(deposit.preAuthorize(any(), org.mockito.ArgumentMatchers.anyLong(), any())).thenReturn("sim_1");
        existingScheduled("marta", TOMORROW_10H);
        Instant candidate = TOMORROW_10H.plus(Duration.ofMinutes(candidateOffsetMinutes));

        if (accepted) {
            assertThat(service.reserveScheduled(vehicleId, "pedro", candidate, "tok_visa").guestId()).isEqualTo("pedro");
        } else {
            assertThatThrownBy(() -> service.reserveScheduled(vehicleId, "pedro", candidate, "tok_visa"))
                    .isInstanceOfSatisfying(BusinessRuleConflict.class, e -> assertThat(e.rule()).isEqualTo("BR7"))
                    .hasMessage("A bicicleta já está reservada nesse período.");
            verify(deposit, never()).preAuthorize(any(), org.mockito.ArgumentMatchers.anyLong(), any());
            verify(metrics).rejected(BookingMetrics.Kind.SCHEDULED, "BR7");
        }
    }

    @Test
    void aCancelledReservationDoesNotBlockTheCalendar() {
        when(deposit.preAuthorize(any(), org.mockito.ArgumentMatchers.anyLong(), any())).thenReturn("sim_1");
        Reservation marta = existingScheduled("marta", TOMORROW_10H);
        ReservationFixtures.stored(reservations, marta.withStatus(Reservation.Status.CANCELLED));

        assertThat(service.reserveScheduled(vehicleId, "pedro", TOMORROW_10H, "tok_visa").guestId()).isEqualTo("pedro");
    }

    @ParameterizedTest(name = "estado {0} da bicicleta: aceite = {1}")
    @CsvSource({"AVAILABLE, true", "RESERVED, true", "IN_USE, true", "MAINTENANCE, false", "DISABLED, false", "RETIRED, false"})
    void br1ForAPeriodOnlyRequiresTheVehicleToBeInService(Vehicle.Status status, boolean accepted) {
        givenVehicle(0, status);
        when(deposit.preAuthorize(any(), org.mockito.ArgumentMatchers.anyLong(), any())).thenReturn("sim_1");

        if (accepted) {
            assertThat(service.reserveScheduled(vehicleId, "marta", TOMORROW_10H, "tok_visa").vehicleId()).isEqualTo(vehicleId);
        } else {
            assertRule(() -> service.reserveScheduled(vehicleId, "marta", TOMORROW_10H, "tok_visa"), "BR1");
            verify(deposit, never()).preAuthorize(any(), org.mockito.ArgumentMatchers.anyLong(), any());
        }
    }

    @Test
    void br1RejectsAnUnknownVehicleForAPeriod() {
        assertRule(() -> service.reserveScheduled(UUID.randomUUID(), "marta", TOMORROW_10H, "tok_visa"), "BR1");
    }

    @Test
    void br13AndBr14ArePropagatedWithTheStartOfThePeriodAndNeverPreAuthorize() {
        org.mockito.Mockito.doThrow(new ReservationRuleViolation("BR13", "Fora da estadia."))
                .when(eligibility).assertCanReserve("marta", TOMORROW_10H);

        assertRule(() -> service.reserveScheduled(vehicleId, "marta", TOMORROW_10H, "tok_visa"), "BR13");
        verify(deposit, never()).preAuthorize(any(), org.mockito.ArgumentMatchers.anyLong(), any());
        verify(metrics).rejected(BookingMetrics.Kind.SCHEDULED, "BR13");
    }

    @Test
    void br8CountsAScheduledReservationAsActive() {
        when(deposit.preAuthorize(any(), org.mockito.ArgumentMatchers.anyLong(), any())).thenReturn("sim_1");
        service.reserveScheduled(vehicleId, "marta", TOMORROW_10H, "tok_visa");
        UUID other = UUID.randomUUID();
        vehicles.save(new Vehicle(other, "B-18", "hotel-alvina-mar", "E_BIKE", 80, Vehicle.Status.AVAILABLE));

        assertRule(() -> service.reserveNow(other, "marta", "tok_visa"), "BR8");
        assertRule(() -> service.reserveScheduled(other, "marta", TOMORROW_10H.plus(Duration.ofDays(1)), "tok_visa"), "BR8");
    }

    @Test
    void br9DeclinedDepositForAPeriodLeavesNoReservation() {
        when(deposit.preAuthorize("marta", 2500, "tok_chargeDeclined")).thenThrow(new DepositRefused("recusado"));

        assertRule(() -> service.reserveScheduled(vehicleId, "marta", TOMORROW_10H, "tok_chargeDeclined"), "BR9");
        assertThat(reservations.findForGuest("marta")).isEmpty();
        verify(metrics).rejected(BookingMetrics.Kind.SCHEDULED, "BR9");
    }

    @Test
    void reserveNowCountsAcceptedAndRejectedByRule() {
        when(deposit.preAuthorize(any(), org.mockito.ArgumentMatchers.anyLong(), any())).thenReturn("sim_1");
        service.reserveNow(vehicleId, "marta", "tok_visa");
        assertRule(() -> service.reserveNow(vehicleId, "pedro", "tok_visa"), "BR7");

        verify(metrics).accepted(BookingMetrics.Kind.IMMEDIATE);
        verify(metrics).rejected(BookingMetrics.Kind.IMMEDIATE, "BR7");
    }


    private Reservation confirmedFor(String guest, Instant start) {
        return existingScheduled(guest, start);
    }

    @Test
    void maintenanceCancelsEveryConfirmedReservationOfTheBikeAndReleasesTheirDeposits() {
        Reservation marta = confirmedFor("marta", TOMORROW_10H);
        Reservation pedro = confirmedFor("pedro", TOMORROW_10H.plus(Duration.ofDays(1)));
        UUID otherBike = UUID.randomUUID();
        Reservation duarte = ReservationFixtures.stored(reservations, Reservation.scheduled(UUID.randomUUID(), otherBike,
                "duarte", TOMORROW_10H, terms.pickupWindow(), terms.maxDuration(), 2500, 1).withAuthorization("sim_duarte"));

        List<Reservation> cancelled = service.cancelForMaintenance(vehicleId);

        assertThat(cancelled).extracting(Reservation::id).containsExactlyInAnyOrder(marta.id(), pedro.id());
        assertThat(reservations.findById(marta.id())).hasValueSatisfying(r -> {
            assertThat(r.status()).isEqualTo(Reservation.Status.CANCELLED);
            assertThat(r.cancelledAt()).isEqualTo(NOW);
        });
        assertThat(reservations.findById(pedro.id())).hasValueSatisfying(r -> assertThat(r.status()).isEqualTo(Reservation.Status.CANCELLED));
        assertThat(reservations.findById(duarte.id())).hasValueSatisfying(r -> assertThat(r.status()).isEqualTo(Reservation.Status.RESERVED));
        verify(deposit).release("sim_marta");
        verify(deposit).release("sim_pedro");
        verify(deposit, never()).release("sim_duarte");
        verify(metrics, org.mockito.Mockito.times(2)).cancelled();
    }

    @Test
    void maintenanceLeavesTheHeldBikeForTheFleetToTakeOutOfService() {
        when(deposit.preAuthorize("marta", 2500, "tok_visa")).thenReturn("sim_1");
        UUID id = service.reserveNow(vehicleId, "marta", "tok_visa").id();

        service.cancelForMaintenance(vehicleId);

        assertThat(reservations.findById(id)).hasValueSatisfying(r -> assertThat(r.status()).isEqualTo(Reservation.Status.CANCELLED));
        assertThat(vehicles.findById(vehicleId).orElseThrow().status()).isEqualTo(Vehicle.Status.RESERVED);
        verify(deposit).release("sim_1");
    }

    @Test
    void maintenanceDoesNotTouchATripInProgress() {
        Reservation marta = ReservationFixtures.stored(reservations, Reservation.scheduled(UUID.randomUUID(), vehicleId,
                "marta", NOW, terms.pickupWindow(), terms.maxDuration(), 2500, 1).withAuthorization("sim_marta")
                .withStatus(Reservation.Status.CONVERTED));

        assertThat(service.cancelForMaintenance(vehicleId)).isEmpty();

        assertThat(reservations.findById(marta.id())).hasValueSatisfying(r -> assertThat(r.status()).isEqualTo(Reservation.Status.CONVERTED));
        verify(deposit, never()).release(any());
    }

    @Test
    void theOwnerCancelsAReservationThatHasNotStartedAndTheDepositIsReleased() {
        Reservation marta = confirmedFor("marta", TOMORROW_10H);

        Reservation cancelled = service.cancel(marta.id(), "marta");

        assertThat(cancelled.status()).isEqualTo(Reservation.Status.CANCELLED);
        assertThat(cancelled.cancelledAt()).isEqualTo(NOW);
        assertThat(reservations.findById(marta.id())).hasValueSatisfying(r -> assertThat(r.status()).isEqualTo(Reservation.Status.CANCELLED));
        verify(deposit).release("sim_marta");
        verify(metrics).cancelled();
    }

    @ParameterizedTest(name = "início {0} s depois de agora, janela de 15 min: cancelável = {1}")
    @CsvSource({"1, true", "0, true", "-900, true", "-901, false"})
    void cancellingFollowsThePickupWindowBoundary(long startOffsetSeconds, boolean allowed) {
        Reservation marta = confirmedFor("marta", NOW.plusSeconds(startOffsetSeconds));

        if (allowed) {
            assertThat(service.cancel(marta.id(), "marta").status()).isEqualTo(Reservation.Status.CANCELLED);
        } else {
            assertRule(() -> service.cancel(marta.id(), "marta"), "RESERVATION_LIFECYCLE");
            verify(deposit, never()).release(any());
            verify(metrics).rejected(BookingMetrics.Kind.SCHEDULED, "RESERVATION_LIFECYCLE");
        }
    }

    @Test
    void cancellingAnImmediateReservationBeforeTheUnlockFreesTheVehicleAndTheDeposit() {
        when(deposit.preAuthorize("marta", 2500, "tok_visa")).thenReturn("sim_1");
        UUID id = service.reserveNow(vehicleId, "marta", "tok_visa").id();

        service.cancel(id, "marta");

        assertThat(vehicles.findById(vehicleId).orElseThrow().status()).isEqualTo(Vehicle.Status.AVAILABLE);
        verify(deposit).release("sim_1");
    }

    @Test
    void cancellingAFutureReservationDoesNotFreeAVehicleHeldBySomeoneElse() {
        Reservation marta = confirmedFor("marta", TOMORROW_10H);
        givenVehicle(80, Vehicle.Status.RESERVED);

        service.cancel(marta.id(), "marta");

        assertThat(vehicles.findById(vehicleId).orElseThrow().status()).isEqualTo(Vehicle.Status.RESERVED);
    }

    @ParameterizedTest
    @EnumSource(value = Vehicle.Status.class, names = {"IN_USE", "MAINTENANCE", "DISABLED", "RETIRED"})
    void cancellingInsideTheWindowKeepsTheStatusOfAVehicleThatIsNotHeld(Vehicle.Status status) {
        Reservation marta = confirmedFor("marta", NOW);
        givenVehicle(80, status);

        service.cancel(marta.id(), "marta");

        assertThat(vehicles.findById(vehicleId).orElseThrow().status()).isEqualTo(status);
    }

    @Test
    void cancellingAfterTheTripStartedIsAConflictAndKeepsTheDeposit() {
        Reservation marta = confirmedFor("marta", NOW);
        service.markUnlocked(marta.id());

        assertThatThrownBy(() -> service.cancel(marta.id(), "marta"))
                .isInstanceOfSatisfying(pt.marazul.shared.domain.BusinessRuleConflict.class,
                        e -> assertThat(e.rule()).isEqualTo("RESERVATION_LIFECYCLE"));
        assertThat(vehicles.findById(vehicleId).orElseThrow().status()).isEqualTo(Vehicle.Status.IN_USE);
        verify(deposit, never()).release(any());
    }

    @Test
    void anotherGuestCannotCancelAndNothingIsReleased() {
        Reservation pedro = confirmedFor("pedro", TOMORROW_10H);

        assertThatThrownBy(() -> service.cancel(pedro.id(), "marta")).isInstanceOf(NotReservationOwner.class);
        verify(deposit, never()).release(any());
        assertThat(reservations.findById(pedro.id())).hasValueSatisfying(r -> assertThat(r.status()).isEqualTo(Reservation.Status.RESERVED));
    }

    @Test
    void cancellingAnUnknownReservationIsNotFound() {
        assertThatThrownBy(() -> service.cancel(UUID.randomUUID(), "marta")).isInstanceOf(ReservationNotFound.class);
    }

    @Test
    void cancellingTwiceIsALifecycleViolation() {
        Reservation marta = confirmedFor("marta", TOMORROW_10H);
        service.cancel(marta.id(), "marta");

        assertRule(() -> service.cancel(marta.id(), "marta"), "RESERVATION_LIFECYCLE");
        verify(deposit, org.mockito.Mockito.times(1)).release("sim_marta");
    }

    @Test
    void theDepositIsReleasedOnlyAfterTheCommitWhenInsideATransaction() {
        Reservation marta = confirmedFor("marta", TOMORROW_10H);
        org.springframework.transaction.support.TransactionSynchronizationManager.initSynchronization();
        try {
            service.cancel(marta.id(), "marta");
            verify(deposit, never()).release(any());
            completeSynchronizations(org.springframework.transaction.support.TransactionSynchronization.STATUS_COMMITTED);
        } finally {
            org.springframework.transaction.support.TransactionSynchronizationManager.clearSynchronization();
        }

        verify(deposit).release("sim_marta");
    }


    @Test
    void mineReturnsOnlyTheGuestsReservedAndConvertedReservations() {
        Reservation marta = confirmedFor("marta", TOMORROW_10H);
        UUID other = UUID.randomUUID();
        ReservationFixtures.stored(reservations, Reservation.scheduled(UUID.randomUUID(), other, "pedro", TOMORROW_10H, Duration.ofMinutes(15),
                Duration.ofMinutes(240), 2500, 1));
        ReservationFixtures.stored(reservations, Reservation.scheduled(UUID.randomUUID(), other, "marta", TOMORROW_10H.plus(Duration.ofDays(2)),
                Duration.ofMinutes(15), Duration.ofMinutes(240), 2500, 1).withStatus(Reservation.Status.CANCELLED));

        List<Reservation> mine = service.mine("marta");

        assertThat(mine).extracting(Reservation::id).containsExactly(marta.id());
    }


    @Test
    void unlockingAScheduledReservationWhoseVehicleIsStillAvailableReservesItFirstAndStartsTheTrip() {
        Reservation marta = confirmedFor("marta", NOW);

        service.markUnlocked(marta.id());

        assertThat(vehicles.findById(vehicleId).orElseThrow().status()).isEqualTo(Vehicle.Status.IN_USE);
        assertThat(reservations.findById(marta.id())).hasValueSatisfying(r -> assertThat(r.status()).isEqualTo(Reservation.Status.CONVERTED));
        verify(metrics).activated();
    }

    @ParameterizedTest
    @EnumSource(value = Vehicle.Status.class, names = {"IN_USE", "MAINTENANCE", "DISABLED", "RETIRED"})
    void unlockingWhileTheVehicleIsNotAvailableIsBr1AndTheReservationStaysReserved(Vehicle.Status status) {
        Reservation marta = confirmedFor("marta", NOW);
        givenVehicle(80, status);

        assertRule(() -> service.markUnlocked(marta.id()), "BR1");

        assertThat(vehicles.findById(vehicleId).orElseThrow().status()).isEqualTo(status);
        assertThat(reservations.findById(marta.id())).hasValueSatisfying(r -> assertThat(r.status()).isEqualTo(Reservation.Status.RESERVED));
    }
}
