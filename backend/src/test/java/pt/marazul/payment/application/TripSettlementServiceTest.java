package pt.marazul.payment.application;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import pt.marazul.cucumber.MutableClock;
import pt.marazul.payment.domain.ChargeStatus;
import pt.marazul.payment.domain.GuestCharge;
import pt.marazul.payment.domain.SettlementPolicy;
import pt.marazul.payment.infrastructure.SimulatedPaymentGateway;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

class TripSettlementServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-07T19:00:00Z");
    private static final long DEPOSIT = 2500;
    private static final String AUTHORIZATION = "auth-duarte";
    private static final SettlementPolicy POLICY = new SettlementPolicy(3, Duration.ofMinutes(2));

    private final MutableClock clock = new MutableClock(NOW, ZoneOffset.UTC);
    private final FakeGateway gateway = new FakeGateway();
    private final InMemoryChargeRepository charges = new InMemoryChargeRepository();
    private final TripSettlementService service = new TripSettlementService(gateway, charges, POLICY, clock);
    private final UUID tripId = UUID.randomUUID();

    private SettleTrip trip(long chargeCents) {
        return new SettleTrip(tripId, "duarte", AUTHORIZATION, DEPOSIT, chargeCents);
    }

    private void later(Duration duration) {
        clock.set(clock.instant().plus(duration));
    }

    @ParameterizedTest(name = "encargo {0}: captura {1} da caução e liberta o resto")
    @CsvSource({"250, 250", "255, 255", "2500, 2500", "2501, 2500", "5600, 2500"})
    void theChargeIsCapturedFromTheDepositUpToItsAmount(long chargeCents, long captured) {
        service.settle(trip(chargeCents));

        assertThat(gateway.captured).containsExactly(Map.entry(AUTHORIZATION, captured));
        assertThat(gateway.released).isEmpty();
    }

    @Test
    void theGatewayCallsUseTheTripAsIdempotencyKey() {
        service.settle(trip(5600));

        assertThat(gateway.keys).containsExactly(tripId + ":capture", tripId + ":charge");
    }

    @Test
    void a250CentTripLeavesTheRestOfTheDepositReleased() {
        GuestCharge charge = service.settle(trip(250));

        assertThat(charge.settlement().releasedCents()).isEqualTo(2250);
        assertThat(charge.status()).isEqualTo(ChargeStatus.CAPTURED);
        assertThat(charge.settledAt()).isEqualTo(NOW);
        assertThat(charges.findByTripId(tripId)).contains(charge);
    }

    @Test
    void aZeroChargeReleasesTheWholeDepositWithoutCapturing() {
        GuestCharge charge = service.settle(trip(0));

        assertThat(gateway.captured).isEmpty();
        assertThat(gateway.released).containsExactly(AUTHORIZATION);
        assertThat(charge.settlement().releasedCents()).isEqualTo(DEPOSIT);
    }

    @Test
    void the56EuroTripCaptures25AndCharges31Separately() {
        GuestCharge charge = service.settle(trip(5600));

        assertThat(gateway.charged).containsExactly(Map.entry("duarte", 3100L));
        assertThat(charge.status()).isEqualTo(ChargeStatus.CHARGED);
    }

    @Test
    void aDeclinedSeparateChargeLeavesThe31EurosPendingWithoutRetrying() {
        gateway.declineCharges = true;

        GuestCharge charge = service.settle(trip(5600));

        assertThat(charge.status()).isEqualTo(ChargeStatus.PENDING);
        assertThat(charge.pendingCents()).isEqualTo(3100);
        later(Duration.ofHours(1));
        assertThat(service.retryDue()).isZero();
    }

    @Test
    void theRecordIsWrittenBeforeTheGatewayIsCalled() {
        gateway.unavailableFor(1);

        GuestCharge charge = service.settle(trip(250));

        assertThat(charge.status()).isEqualTo(ChargeStatus.FAILED);
        assertThat(charge.attempts()).isEqualTo(1);
        assertThat(charge.lastError()).contains("gateway indisponível");
        assertThat(charges.findByTripId(tripId)).contains(charge);
    }

    @Test
    void aGatewayOutageIsRecordedAsFailedAndRecoveredByTheRetryAfterTheDelay() {
        gateway.unavailableFor(1);
        service.settle(trip(5600));

        later(Duration.ofSeconds(119));
        assertThat(service.retryDue()).isZero();
        later(Duration.ofSeconds(1));
        assertThat(service.retryDue()).isEqualTo(1);

        GuestCharge recovered = charges.findByTripId(tripId).orElseThrow();
        assertThat(recovered.status()).isEqualTo(ChargeStatus.CHARGED);
        assertThat(recovered.attempts()).isEqualTo(2);
        assertThat(gateway.captured).containsExactly(Map.entry(AUTHORIZATION, 2500L));
        assertThat(gateway.charged).containsExactly(Map.entry("duarte", 3100L));
    }

    @Test
    void aSeparateChargeOutageAfterTheCaptureIsRetriedWithTheSameKeys() {
        gateway.chargesUnavailable = true;
        GuestCharge failed = service.settle(trip(5600));
        assertThat(failed.status()).isEqualTo(ChargeStatus.FAILED);

        gateway.chargesUnavailable = false;
        later(POLICY.retryDelay());
        service.retryDue();

        assertThat(charges.findByTripId(tripId)).map(GuestCharge::status).contains(ChargeStatus.CHARGED);
        assertThat(gateway.keys).containsExactly(tripId + ":capture", tripId + ":capture", tripId + ":charge");
    }

    @Test
    void afterTheLastAttemptTheChargeStaysFailedAndIsNoLongerRetried() {
        gateway.unavailableFor(10);
        service.settle(trip(250));
        for (int i = 0; i < 5; i++) {
            later(POLICY.retryDelay());
            service.retryDue();
        }

        GuestCharge charge = charges.findByTripId(tripId).orElseThrow();
        assertThat(charge.status()).isEqualTo(ChargeStatus.FAILED);
        assertThat(charge.attempts()).isEqualTo(POLICY.maxAttempts());
        assertThat(charge.retrying(POLICY)).isFalse();
    }

    @Test
    void whenRecordingTheResultFailsAfterTheCaptureTheRetryNeverCapturesTwice() {
        SimulatedPaymentGateway simulator = new SimulatedPaymentGateway();
        TripSettlementService withSimulator = new TripSettlementService(simulator, charges, POLICY, clock);
        String authorization = simulator.preAuthorize("duarte", DEPOSIT, "tok_visa");
        charges.failNextUpdates(1);
        SettleTrip settle = new SettleTrip(tripId, "duarte", authorization, DEPOSIT, 5600);

        try {
            withSimulator.settle(settle);
        } catch (IllegalStateException databaseDown) {
            assertThat(charges.findByTripId(tripId)).map(GuestCharge::status).contains(ChargeStatus.SETTLING);
        }
        later(POLICY.retryDelay());
        withSimulator.retryDue();

        assertThat(charges.findByTripId(tripId)).map(GuestCharge::status).contains(ChargeStatus.CHARGED);
        assertThat(simulator.capturedCents(authorization)).contains(2500L);
        assertThat(simulator.releasedCents(authorization)).contains(0L);
        assertThat(simulator.chargedCents(tripId + ":charge")).isEqualTo(3100);
        assertThat(simulator.chargeCount()).isEqualTo(1);
    }

    @Test
    void aPartialCaptureReleasesTheRestOfTheAuthorization() {
        SimulatedPaymentGateway simulator = new SimulatedPaymentGateway();
        String authorization = simulator.preAuthorize("marta", DEPOSIT, "tok_visa");

        new TripSettlementService(simulator, charges, POLICY, clock)
                .settle(new SettleTrip(tripId, "marta", authorization, DEPOSIT, 255));

        assertThat(simulator.capturedCents(authorization)).contains(255L);
        assertThat(simulator.releasedCents(authorization)).contains(2245L);
    }

    @Test
    void settlingTheSameTripTwiceNeverChargesTwice() {
        GuestCharge first = service.settle(trip(5600));
        int calls = gateway.calls();

        GuestCharge second = service.settle(trip(5600));

        assertThat(second).isEqualTo(first);
        assertThat(gateway.calls()).isEqualTo(calls);
    }

    @Test
    void twoRetriesAtTheSameTimeAttemptTheChargeOnlyOnce() throws Exception {
        gateway.unavailableFor(1);
        service.settle(trip(250));
        later(POLICY.retryDelay());
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch go = new CountDownLatch(1);
        Callable<Integer> retry = () -> {
            go.await();
            return service.retryDue();
        };
        try {
            Future<Integer> first = pool.submit(retry);
            Future<Integer> second = pool.submit(retry);
            go.countDown();
            assertThat(first.get(10, TimeUnit.SECONDS) + second.get(10, TimeUnit.SECONDS)).isEqualTo(1);
        } finally {
            pool.shutdownNow();
        }
        assertThat(gateway.captured).hasSize(1);
    }

    @Test
    void aChargeRecordedByAnotherSettlementIsReturnedAsItIs() {
        GuestCharge first = service.settle(trip(250));
        InMemoryChargeRepository racing = new InMemoryChargeRepository() {
            @Override
            public java.util.Optional<GuestCharge> findByTripId(UUID id) {
                return id.equals(tripId) && !inserted ? java.util.Optional.empty() : charges.findByTripId(id);
            }

            private boolean inserted;

            @Override
            public GuestCharge insert(GuestCharge charge) {
                inserted = true;
                throw new ChargeAlreadyRecorded(charge.tripId());
            }
        };

        GuestCharge result = new TripSettlementService(gateway, racing, POLICY, clock).settle(trip(250));

        assertThat(result).isEqualTo(first);
    }

    @Test
    void theChargeIsListedForTheGuest() {
        GuestCharge charge = service.settle(trip(255));

        assertThat(service.forTrip(tripId)).contains(charge);
        assertThat(service.ofGuest("duarte")).containsExactly(charge);
        assertThat(service.ofGuest("marta")).isEmpty();
        assertThat(service.policy()).isEqualTo(POLICY);
    }
}
