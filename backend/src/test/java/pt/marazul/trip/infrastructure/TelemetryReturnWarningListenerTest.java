package pt.marazul.trip.infrastructure;

import org.junit.jupiter.api.Test;
import pt.marazul.telemetry.api.TelemetryReadingReceived;
import pt.marazul.trip.application.FakeAutonomyPort;
import pt.marazul.trip.application.ReturnWarningService;
import pt.marazul.trip.application.TripRepository;
import pt.marazul.trip.domain.ReturnWarning;
import pt.marazul.trip.domain.Trip;
import pt.marazul.trip.domain.TripFixtures;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

class TelemetryReturnWarningListenerTest {
    private static final Instant NOW = Instant.parse("2026-12-01T15:20:03Z");
    private static final Instant ORIGIN_AT = Instant.parse("2026-12-01T15:20:00Z");

    private static TelemetryReadingReceived reading(String vehicleCode, int battery) {
        return reading(vehicleCode, battery, false);
    }

    private static TelemetryReadingReceived reading(String vehicleCode, int battery, boolean locked) {
        return new TelemetryReadingReceived(vehicleCode, ORIGIN_AT, battery, locked, locked ? "hotel-alvina-mar" : null, false);
    }

    @Test
    void aTelemetryReadingReachesTheWarningService() {
        InMemoryTripRepository trips = new InMemoryTripRepository();
        Trip trip = trips.save(TripFixtures.toViewpoint("B-17", "marta"));
        TelemetryReturnWarningListener listener = new TelemetryReturnWarningListener(new ReturnWarningService(trips,
                new FakeAutonomyPort(null), latency -> { }, Clock.fixed(NOW, ZoneOffset.UTC)));

        listener.on(reading("B-17", 24));

        assertThat(trips.findById(trip.id()).orElseThrow().hasReturnWarning()).isTrue();
    }

    @Test
    void aLockedReadingReachesTheWarningServiceAsLockedAndDoesNotWarn() {
        InMemoryTripRepository trips = new InMemoryTripRepository();
        Trip trip = trips.save(TripFixtures.toViewpoint("B-17", "marta"));
        TelemetryReturnWarningListener listener = new TelemetryReturnWarningListener(new ReturnWarningService(trips,
                new FakeAutonomyPort(null), latency -> { }, Clock.fixed(NOW, ZoneOffset.UTC)));

        listener.on(reading("B-17", 10, true));

        assertThat(trips.findById(trip.id()).orElseThrow().hasReturnWarning()).isFalse();
    }

    @Test
    void aFailureWhileWarningDoesNotBreakTheOtherReadingListeners() {
        TripRepository failing = new TripRepository() {
            @Override
            public Trip save(Trip trip) {
                throw new IllegalStateException("base de dados indisponível");
            }

            @Override
            public Optional<Trip> findById(UUID id) {
                return Optional.empty();
            }

            @Override
            public List<Trip> findByGuest(String guestId) {
                return List.of();
            }

            @Override
            public Optional<Trip> findLatestOfVehicle(String vehicleCode) {
                throw new IllegalStateException("base de dados indisponível");
            }

            @Override
            public boolean recordReturnWarning(UUID tripId, ReturnWarning warning) {
                throw new IllegalStateException("base de dados indisponível");
            }
        };
        TelemetryReturnWarningListener listener = new TelemetryReturnWarningListener(new ReturnWarningService(failing,
                new FakeAutonomyPort(null), latency -> { }, Clock.fixed(NOW, ZoneOffset.UTC)));

        assertThatCode(() -> listener.on(reading("B-17", 24))).doesNotThrowAnyException();
    }
}
