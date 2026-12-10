package pt.marazul.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import pt.marazul.booking.application.ReservationRepository;
import pt.marazul.booking.application.ReservationService;
import pt.marazul.booking.domain.Reservation;
import pt.marazul.fleet.api.FleetApi;
import pt.marazul.fleet.api.VehicleView;
import pt.marazul.identity.application.ImportStays;
import pt.marazul.identity.application.MinorAuthorizationService;
import pt.marazul.identity.domain.OccupantDraft;
import pt.marazul.identity.domain.StayDraft;
import pt.marazul.payment.application.PaymentDeclined;
import pt.marazul.payment.application.PaymentGateway;
import pt.marazul.shared.domain.BusinessRuleConflict;
import pt.marazul.shared.domain.BusinessRuleViolation;
import pt.marazul.shared.infrastructure.ClockConfiguration;
import pt.marazul.support.FleetFixtures;
import pt.marazul.support.TestcontainersConfiguration;

@SpringBootTest
@Import({TestcontainersConfiguration.class, ReservationConcurrencyIT.TestBeans.class})
class ReservationConcurrencyIT {
    private static final Instant NOW = Instant.parse("2026-06-15T12:00:00Z");
    private static final int GUESTS = 20;

    /** Relógio fixo (as estadias estão ativas) e gateway que conta pedidos; recusa e falha por token. */
    @TestConfiguration(proxyBeanMethods = false)
    static class TestBeans {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(NOW, ClockConfiguration.OPERATING_ZONE);
        }

        @Bean
        @Primary
        CountingGateway countingGateway() {
            return new CountingGateway();
        }
    }

    static class CountingGateway implements PaymentGateway {
        final AtomicInteger preAuthorizations = new AtomicInteger();
        final List<String> released = new java.util.concurrent.CopyOnWriteArrayList<>();

        @Override
        public String preAuthorize(String customerRef, long amountCents, String paymentMethod) {
            preAuthorizations.incrementAndGet();
            if ("tok_chargeDeclined".equals(paymentMethod)) {
                throw new PaymentDeclined("recusado");
            }
            if ("tok_gatewayDown".equals(paymentMethod)) {
                throw new IllegalStateException("gateway indisponível");
            }
            return "sim_" + UUID.randomUUID();
        }

        @Override
        public void release(String authorizationId) {
            released.add(authorizationId);
        }

        @Override
        public void captureAndReleaseRest(String authorizationId, long amountCents, String idempotencyKey) {
            throw new UnsupportedOperationException("As reservas não capturam a caução.");
        }

        @Override
        public void chargeApart(String customerRef, String authorizationId, long amountCents, String idempotencyKey) {
            throw new UnsupportedOperationException("As reservas não cobram à parte.");
        }
    }

    @Autowired ReservationService service;
    @Autowired ReservationRepository reservations;
    @Autowired FleetApi fleet;
    @Autowired ApplicationEventPublisher events;
    @Autowired ImportStays importStays;
    @Autowired MinorAuthorizationService minorAuthorization;
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager transactions;
    @Autowired CountingGateway gateway;
    @MockitoSpyBean FleetApi fleetSpy;

    private UUID vehicleId;
    private final List<UUID> guestIds = new ArrayList<>();

    @BeforeEach
    void setUp() {
        gateway.preAuthorizations.set(0);
        gateway.released.clear();
        vehicleId = FleetFixtures.availableVehicle(fleet, events, 80);
    }

    @AfterEach
    void cleanUp() {
        jdbc.update("delete from booking_reservation where vehicle_id = ?", vehicleId);
    }

    private OccupantDraft adult(String ref) {
        return new OccupantDraft(ref, ref, LocalDate.of(1990, 1, 1), false);
    }

    /** Importa uma estadia ativa e devolve os ids dos hóspedes pela ordem dos ocupantes. */
    private List<UUID> stay(OccupantDraft... occupants) {
        String ref = "IT-" + UUID.randomUUID();
        importStays.importStays(List.of(new StayDraft(ref, NOW.minus(1, ChronoUnit.DAYS), NOW.plus(5, ChronoUnit.DAYS),
                List.of(occupants))));
        List<UUID> ids = new ArrayList<>();
        for (OccupantDraft o : occupants) {
            ids.add(jdbc.queryForObject("select g.id from identity_guest g join identity_stay s on s.id = g.stay_id "
                    + "where s.external_ref = ? and g.ref = ?", UUID.class, ref, o.ref()));
        }
        guestIds.addAll(ids);
        return ids;
    }

    private int reservationRows() {
        return jdbc.queryForObject("select count(*) from booking_reservation where vehicle_id = ?", Integer.class, vehicleId);
    }

    private VehicleView.Status vehicleStatus() {
        return fleet.findById(vehicleId).orElseThrow().status();
    }

    @RepeatedTest(10)
    void onlyOneOfTwentyConcurrentGuestsReservesAndOnlyTheWinnerPreAuthorizes() throws Exception {
        OccupantDraft[] occupants = new OccupantDraft[GUESTS];
        for (int i = 0; i < GUESTS; i++) {
            occupants[i] = adult("hospede-" + i);
        }
        List<UUID> guests = stay(occupants);
        ExecutorService pool = Executors.newFixedThreadPool(GUESTS);
        CountDownLatch ready = new CountDownLatch(GUESTS);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<Object>> results = new ArrayList<>();
        try {
            for (UUID guest : guests) {
                results.add(pool.submit(() -> {
                    ready.countDown();
                    go.await();
                    return service.reserveNow(vehicleId, guest.toString(), "tok_visa");
                }));
            }
            assertThat(ready.await(30, TimeUnit.SECONDS)).isTrue();
            go.countDown();
            int successes = 0;
            int conflicts = 0;
            for (Future<Object> result : results) {
                try {
                    result.get(60, TimeUnit.SECONDS);
                    successes++;
                } catch (ExecutionException e) {
                    assertThat(e.getCause()).isInstanceOfSatisfying(BusinessRuleConflict.class,
                            c -> assertThat(c.rule()).isEqualTo("BR7"));
                    conflicts++;
                }
            }
            assertThat(successes).isEqualTo(1);
            assertThat(conflicts).isEqualTo(GUESTS - 1);
        } finally {
            pool.shutdownNow();
        }

        assertThat(gateway.preAuthorizations.get()).isEqualTo(1);
        assertThat(reservationRows()).isEqualTo(1);
        assertThat(vehicleStatus()).isEqualTo(VehicleView.Status.RESERVED);
    }

    @Test
    void aScheduledReservationNotYetActivatedCanBeUnlockedAtItsStart() {
        UUID marta = stay(adult("marta")).get(0);
        UUID id = UUID.randomUUID();
        reservations.insert(Reservation.scheduled(id, vehicleId, marta.toString(), NOW.minus(1, ChronoUnit.MINUTES),
                Duration.ofMinutes(15), Duration.ofMinutes(240), 2500, 1));

        service.markUnlocked(id);

        assertThat(vehicleStatus()).isEqualTo(VehicleView.Status.IN_USE);
        assertThat(jdbc.queryForObject("select status from booking_reservation where id = ?", String.class, id))
                .isEqualTo("CONVERTED");
    }

    @Test
    void aTripThatStartsWhileTheCancellationWaitsForTheLockIsNotCancelled() throws Exception {
        UUID marta = stay(adult("marta")).get(0);
        UUID id = service.reserveNow(vehicleId, marta.toString(), "tok_visa").id();
        ExecutorService pool = Executors.newSingleThreadExecutor();
        try {
            Future<?> cancellation = new TransactionTemplate(transactions).execute(status -> {
                jdbc.queryForList("select pg_advisory_xact_lock(hashtextextended(cast(? as text), 0))", vehicleId.toString());
                Future<?> waiting = pool.submit(() -> service.cancel(id, marta.toString()));
                await().atMost(Duration.ofSeconds(10)).until(() -> jdbc.queryForObject(
                        "select count(*) from pg_locks where locktype = 'advisory' and not granted", Integer.class) > 0);
                jdbc.update("update booking_reservation set status = 'CONVERTED' where id = ?", id);
                return waiting;
            });
            assertThatThrownBy(() -> cancellation.get(10, TimeUnit.SECONDS))
                    .hasCauseInstanceOf(BusinessRuleConflict.class);
        } finally {
            pool.shutdownNow();
        }

        assertThat(jdbc.queryForObject("select status from booking_reservation where id = ?", String.class, id))
                .isEqualTo("CONVERTED");
        assertThat(gateway.released).isEmpty();
    }

    @Test
    void aDeclinedCardLeavesNoReservationAndTheVehicleAvailable() {
        UUID marta = stay(adult("marta")).get(0);

        assertThatThrownBy(() -> service.reserveNow(vehicleId, marta.toString(), "tok_chargeDeclined"))
                .isInstanceOfSatisfying(BusinessRuleViolation.class, e -> assertThat(e.rule()).isEqualTo("BR9"));

        assertThat(jdbc.queryForObject("select count(*) from booking_reservation where guest_id = ?", Integer.class,
                marta.toString())).isZero();
        assertThat(vehicleStatus()).isEqualTo(VehicleView.Status.AVAILABLE);
    }

    @Test
    void aGatewayFailureThatIsNotARefusalLeavesNothingAndPropagates() {
        UUID marta = stay(adult("marta")).get(0);

        assertThatThrownBy(() -> service.reserveNow(vehicleId, marta.toString(), "tok_gatewayDown"))
                .isInstanceOf(IllegalStateException.class).hasMessage("gateway indisponível");

        assertThat(reservationRows()).isZero();
        assertThat(vehicleStatus()).isEqualTo(VehicleView.Status.AVAILABLE);
    }

    @Test
    void aFailureAfterPreAuthorizationRollsBackAndReleasesTheDepositOnce() {
        UUID marta = stay(adult("marta")).get(0);
        doThrow(new IllegalStateException("frota indisponível")).when(fleetSpy).markReserved(any());

        assertThatThrownBy(() -> service.reserveNow(vehicleId, marta.toString(), "tok_visa"))
                .isInstanceOf(RuntimeException.class).hasMessageContaining("frota indisponível");

        assertThat(reservationRows()).isZero();
        assertThat(vehicleStatus()).isEqualTo(VehicleView.Status.AVAILABLE);
        assertThat(gateway.preAuthorizations.get()).isEqualTo(1);
        assertThat(gateway.released).hasSize(1);
    }

    @Test
    void aGuestOneDayShortOf16WithoutAuthorizationIsRefusedWithBr14AndNothingIsSaved() {
        UUID ines = stay(new OccupantDraft("ines", "ines", LocalDate.of(2010, 6, 16), false)).get(0);

        assertThatThrownBy(() -> service.reserveNow(vehicleId, ines.toString(), "tok_visa"))
                .isInstanceOfSatisfying(BusinessRuleViolation.class, e -> assertThat(e.rule()).isEqualTo("BR14"));

        assertThat(reservationRows()).isZero();
        assertThat(gateway.preAuthorizations.get()).isZero();
        assertThat(vehicleStatus()).isEqualTo(VehicleView.Status.AVAILABLE);
    }

    @Test
    void duarteWith16YearsAndAnAdultAuthorizationReserves() {
        List<UUID> ids = stay(adult("marta"), new OccupantDraft("duarte", "duarte", LocalDate.of(2010, 6, 15), false));
        minorAuthorization.authorize(ids.get(0), ids.get(1));

        assertThat(service.reserveNow(vehicleId, ids.get(1).toString(), "tok_visa").vehicleId()).isEqualTo(vehicleId);

        assertThat(reservationRows()).isEqualTo(1);
        assertThat(vehicleStatus()).isEqualTo(VehicleView.Status.RESERVED);
    }
}
