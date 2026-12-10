package pt.marazul.trip.application;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import pt.marazul.trip.domain.ReturnWarning;
import pt.marazul.trip.domain.Trip;
import pt.marazul.trip.domain.TripFixtures;
import pt.marazul.trip.infrastructure.InMemoryTripRepository;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

class ReturnWarningServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-01T15:20:03Z");
    private static final Instant ORIGIN_AT = Instant.parse("2026-12-01T15:20:00Z");

    private final InMemoryTripRepository trips = new InMemoryTripRepository();
    private final List<Duration> latencies = new ArrayList<>();
    private final ReturnWarningService service = new ReturnWarningService(trips,
            new FakeAutonomyPort(null), latencies::add, Clock.fixed(NOW, ZoneOffset.UTC));

    @ParameterizedTest(name = "leitura de {0} % com 24,3 % exigidos -> aviso: {1}")
    @CsvSource({"24, true", "25, false", "0, true", "100, false"})
    void onlyAReadingBelowTheRequirementWarns(int battery, boolean warns) {
        Trip trip = trips.save(TripFixtures.toViewpoint("B-17", "marta"));

        service.onReading("B-17", battery, false, ORIGIN_AT);

        assertThat(trips.findById(trip.id()).orElseThrow().hasReturnWarning()).isEqualTo(warns);
        assertThat(latencies).hasSize(warns ? 1 : 0);
    }

    @Test
    void theWarningRecordsTheClockInstantAndTheTriggeringReading() {
        Trip trip = trips.save(TripFixtures.toViewpoint("B-17", "marta"));

        service.onReading("B-17", 24, false, ORIGIN_AT);

        assertThat(trips.findById(trip.id()).orElseThrow().returnWarning()).isEqualTo(new ReturnWarning(NOW, 24));
        assertThat(latencies).containsExactly(Duration.ofSeconds(3));
    }

    @Test
    void laterReadingsBelowTheThresholdDoNotRepeatTheWarning() {
        Trip trip = trips.save(TripFixtures.toViewpoint("B-17", "marta"));
        service.onReading("B-17", 24, false, ORIGIN_AT);

        new ReturnWarningService(trips, new FakeAutonomyPort(null), latencies::add,
                Clock.fixed(NOW.plusSeconds(60), ZoneOffset.UTC)).onReading("B-17", 20, false, ORIGIN_AT.plusSeconds(60));
        service.onReading("B-17", 18, false, ORIGIN_AT.plusSeconds(120));

        assertThat(trips.findById(trip.id()).orElseThrow().returnWarning()).isEqualTo(new ReturnWarning(NOW, 24));
        assertThat(latencies).hasSize(1);
    }

    @Test
    void aReadingAheadOfTheClockRecordsAZeroLatency() {
        trips.save(TripFixtures.toViewpoint("B-17", "marta"));

        service.onReading("B-17", 24, false, NOW.plusSeconds(30));

        assertThat(latencies).containsExactly(Duration.ZERO);
    }

    @Test
    void aBikeWithoutATripIsIgnored() {
        service.onReading("B-99", 5, false, ORIGIN_AT);

        assertThat(latencies).isEmpty();
    }

    @Test
    void aTripWithoutARequirementNeverWarns() {
        Trip trip = trips.save(TripFixtures.withoutDestination("B-17", "marta"));

        service.onReading("B-17", 0, false, ORIGIN_AT);

        assertThat(trips.findById(trip.id()).orElseThrow().hasReturnWarning()).isFalse();
        assertThat(latencies).isEmpty();
    }

    @Test
    void onlyTheLatestTripOfTheBikeIsWarned() {
        Trip older = trips.save(new Trip(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), "B-17", "rui",
                TripFixtures.STARTED_AT.minus(Duration.ofDays(1)), TripFixtures.HUB, TripFixtures.VIEWPOINT,
                new BigDecimal("24.3"), null));
        Trip latest = trips.save(TripFixtures.toViewpoint("B-17", "marta"));

        service.onReading("B-17", 24, false, ORIGIN_AT);

        assertThat(trips.findById(older.id()).orElseThrow().hasReturnWarning()).isFalse();
        assertThat(trips.findById(latest.id()).orElseThrow().hasReturnWarning()).isTrue();
    }

    @Test
    void theLatestTripWithoutRequirementShieldsAnOlderTripThatStillAwaitsAWarning() {
        Trip older = trips.save(new Trip(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), "B-17", "rui",
                TripFixtures.STARTED_AT.minus(Duration.ofDays(1)), TripFixtures.HUB, TripFixtures.VIEWPOINT,
                new BigDecimal("24.3"), null));
        Trip latest = trips.save(new Trip(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), "B-17", "marta",
                TripFixtures.STARTED_AT, TripFixtures.HUB, null, null, null));

        service.onReading("B-17", 20, false, ORIGIN_AT);

        assertThat(trips.findById(older.id()).orElseThrow().hasReturnWarning()).isFalse();
        assertThat(trips.findById(latest.id()).orElseThrow().hasReturnWarning()).isFalse();
        assertThat(latencies).isEmpty();
    }

    @ParameterizedTest(name = "leitura de 20 % com a bicicleta trancada = {0} -> aviso: {1}")
    @CsvSource({"true, false", "false, true"})
    void aLockedBikeNeverWarnsBecauseItIsParkedAndNotOnTheTrip(boolean locked, boolean warns) {
        Trip trip = trips.save(TripFixtures.toViewpoint("B-17", "marta"));

        service.onReading("B-17", 20, locked, ORIGIN_AT);

        assertThat(trips.findById(trip.id()).orElseThrow().hasReturnWarning()).isEqualTo(warns);
        assertThat(latencies).hasSize(warns ? 1 : 0);
    }

    @Test
    void aLockedReadingDoesNotConsumeTheWarningOfALaterUnlockedReading() {
        Trip trip = trips.save(TripFixtures.toViewpoint("B-17", "marta"));

        service.onReading("B-17", 10, true, ORIGIN_AT);
        service.onReading("B-17", 24, false, ORIGIN_AT);

        assertThat(trips.findById(trip.id()).orElseThrow().returnWarning()).isEqualTo(new ReturnWarning(NOW, 24));
    }

    @Test
    void twoSimultaneousReadingsBelowTheThresholdIssueASingleWarning() throws Exception {
        Trip trip = trips.save(TripFixtures.toViewpoint("B-17", "marta"));
        CyclicBarrier bothHaveRead = new CyclicBarrier(2);
        InMemoryTripRepository racing = new InMemoryTripRepository(trips) {
            @Override
            public Optional<Trip> findLatestAwaitingReturnWarning(String vehicleCode) {
                Optional<Trip> found = super.findLatestAwaitingReturnWarning(vehicleCode);
                awaitTheOtherReading(bothHaveRead);
                return found;
            }
        };
        ReturnWarningService racingService = new ReturnWarningService(racing, new FakeAutonomyPort(null),
                latencies::add, Clock.fixed(NOW, ZoneOffset.UTC));
        ExecutorService pool = Executors.newFixedThreadPool(2);

        List<Future<?>> readings = List.of(
                pool.submit(() -> racingService.onReading("B-17", 24, false, ORIGIN_AT)),
                pool.submit(() -> racingService.onReading("B-17", 23, false, ORIGIN_AT)));
        for (Future<?> reading : readings) {
            reading.get(5, TimeUnit.SECONDS);
        }
        pool.shutdown();

        assertThat(latencies).hasSize(1);
        assertThat(trips.findById(trip.id()).orElseThrow().returnWarning().batteryPercentage()).isIn(24, 23);
    }

    private static void awaitTheOtherReading(CyclicBarrier barrier) {
        try {
            barrier.await(5, TimeUnit.SECONDS);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
