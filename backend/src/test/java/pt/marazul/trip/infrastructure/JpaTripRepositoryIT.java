package pt.marazul.trip.infrastructure;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import pt.marazul.support.TestcontainersConfiguration;
import pt.marazul.trip.application.TripRepository;
import pt.marazul.trip.domain.ReturnWarning;
import pt.marazul.trip.domain.Trip;
import pt.marazul.trip.domain.TripFixtures;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class JpaTripRepositoryIT {
    @Autowired
    TripRepository repository;

    @Autowired
    JdbcTemplate jdbc;

    private final String vehicleCode = "B-" + UUID.randomUUID();

    @Test
    void aTripWithADestinationIsSavedAndReadBack() {
        Trip trip = repository.save(TripFixtures.toViewpoint(vehicleCode, "marta-" + UUID.randomUUID()));

        assertThat(repository.findById(trip.id())).contains(trip);
        assertThat(repository.findById(trip.id()).orElseThrow().returnRequiredPercentage()).isEqualByComparingTo("24.3");
    }

    @Test
    void aTripWithoutADestinationKeepsTheOptionalColumnsNull() {
        Trip trip = repository.save(TripFixtures.withoutDestination(vehicleCode, "marta-" + UUID.randomUUID()));

        Trip stored = repository.findById(trip.id()).orElseThrow();

        assertThat(stored.destinationCode()).isNull();
        assertThat(stored.returnRequiredPercentage()).isNull();
        assertThat(stored.returnWarning()).isNull();
    }

    @Test
    void theReturnWarningIsStoredWithItsInstantAndBattery() {
        Trip trip = repository.save(TripFixtures.toViewpoint(vehicleCode, "marta-" + UUID.randomUUID()));
        Instant issuedAt = Instant.parse("2026-12-01T15:20:03Z");

        repository.save(trip.withReturnWarning(new ReturnWarning(issuedAt, 24)));

        assertThat(repository.findById(trip.id()).orElseThrow().returnWarning()).isEqualTo(new ReturnWarning(issuedAt, 24));
    }

    @Test
    void theLatestAwaitingTripOfABikeIsTheOneStartedLast() {
        Trip older = new Trip(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), vehicleCode, "rui-" + UUID.randomUUID(),
                TripFixtures.STARTED_AT.minus(Duration.ofDays(1)), TripFixtures.HUB, TripFixtures.VIEWPOINT, new BigDecimal("24.3"), null);
        Trip latest = TripFixtures.toViewpoint(vehicleCode, "marta-" + UUID.randomUUID());
        repository.save(older);
        repository.save(latest);

        assertThat(repository.findLatestAwaitingReturnWarning(vehicleCode)).contains(latest);
    }

    @Test
    void aWarnedTripAndATripWithoutRequirementAreNotAwaiting() {
        Trip warned = repository.save(TripFixtures.toViewpoint(vehicleCode, "marta-" + UUID.randomUUID())
                .withReturnWarning(new ReturnWarning(Instant.parse("2026-12-01T15:20:03Z"), 24)));
        String otherBike = "B-" + UUID.randomUUID();
        repository.save(TripFixtures.withoutDestination(otherBike, "rui-" + UUID.randomUUID()));

        assertThat(repository.findLatestAwaitingReturnWarning(vehicleCode)).isEmpty();
        assertThat(repository.findLatestAwaitingReturnWarning(otherBike)).isEmpty();
        assertThat(repository.findById(warned.id())).isPresent();
    }

    @Test
    void aBikeWithoutTripsHasNoAwaitingTrip() {
        assertThat(repository.findLatestAwaitingReturnWarning("B-000")).isEmpty();
        assertThat(repository.findById(UUID.randomUUID())).isEmpty();
    }

    @Test
    void theWarningIsRecordedOnceAndNeverOverwritten() {
        Trip trip = repository.save(TripFixtures.toViewpoint(vehicleCode, "marta-" + UUID.randomUUID()));
        ReturnWarning first = new ReturnWarning(Instant.parse("2026-12-01T15:20:03Z"), 24);

        boolean recorded = repository.recordReturnWarning(trip.id(), first);
        boolean again = repository.recordReturnWarning(trip.id(), new ReturnWarning(Instant.parse("2026-12-01T15:21:03Z"), 18));

        assertThat(recorded).isTrue();
        assertThat(again).isFalse();
        assertThat(repository.findById(trip.id()).orElseThrow().returnWarning()).isEqualTo(first);
    }

    @Test
    void recordingTheWarningOfAnUnknownTripChangesNothing() {
        assertThat(repository.recordReturnWarning(UUID.randomUUID(), new ReturnWarning(Instant.parse("2026-12-01T15:20:03Z"), 24)))
                .isFalse();
    }

    @Test
    void twoSimultaneousRecordingsOfTheWarningSucceedExactlyOnce() throws Exception {
        Trip trip = repository.save(TripFixtures.toViewpoint(vehicleCode, "marta-" + UUID.randomUUID()));
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        List<Future<Boolean>> results = List.of(
                pool.submit(() -> recordAfter(start, trip, 24)),
                pool.submit(() -> recordAfter(start, trip, 23)));

        start.countDown();
        long recorded = 0;
        for (Future<Boolean> result : results) {
            recorded += result.get(10, TimeUnit.SECONDS) ? 1 : 0;
        }
        pool.shutdown();

        assertThat(recorded).isEqualTo(1);
    }

    private boolean recordAfter(CountDownLatch start, Trip trip, int battery) throws InterruptedException {
        start.await();
        return repository.recordReturnWarning(trip.id(), new ReturnWarning(Instant.parse("2026-12-01T15:20:03Z"), battery));
    }

    @Test
    void theIndexOfTheAwaitingTripsIsPartial() {
        String definition = jdbc.queryForObject(
                "SELECT indexdef FROM pg_indexes WHERE tablename = 'trip_trip' AND indexdef LIKE '%WHERE%'", String.class);

        assertThat(definition).contains("(vehicle_code, started_at DESC)", "return_required_pp IS NOT NULL",
                "return_warning_at IS NULL");
    }

    @Test
    void theVehicleCodeIsIndexedForTheTelemetryLookup() {
        List<String> indexes = jdbc.queryForList(
                "SELECT indexdef FROM pg_indexes WHERE tablename = 'trip_trip'", String.class);

        assertThat(indexes).anyMatch(definition -> definition.contains("(vehicle_code"));
    }

    @Test
    void theDatabaseRefusesAWarningInstantWithoutItsBattery() {
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO trip_trip (id, reservation_id, vehicle_id, vehicle_code, guest_id, started_at,
                                       origin_hub_code, return_warning_at)
                VALUES (?, ?, ?, 'B-17', 'marta', now(), 'hotel-alvina-mar', now())""",
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void aReservationStartsAtMostOneTrip() {
        Trip trip = repository.save(TripFixtures.toViewpoint(vehicleCode, "marta-" + UUID.randomUUID()));
        Trip again = new Trip(UUID.randomUUID(), trip.reservationId(), trip.vehicleId(), vehicleCode, trip.guestId(),
                trip.startedAt(), trip.originHubCode(), null, null, null);

        assertThatThrownBy(() -> repository.save(again)).isInstanceOf(DataIntegrityViolationException.class);
    }
}
