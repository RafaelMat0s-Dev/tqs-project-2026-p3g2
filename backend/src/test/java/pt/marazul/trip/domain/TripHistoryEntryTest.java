package pt.marazul.trip.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TripHistoryEntryTest {
    private static final String MARTA = UUID.randomUUID().toString();

    @Test
    void aFinishedTripUsesReturnDurationChargeAndPendingAmount() {
        Trip trip = TripFixtures.withoutDestination("B-03", MARTA);
        TripReturn returned = TripReturn.of(trip.id(), trip.startedAt(), "praia-da-ribeira",
                trip.startedAt().plus(Duration.ofMinutes(600)), 1, FareFixtures.CONTRACT_V1);

        TripHistoryEntry settled = TripHistoryEntry.ofFinished(trip, returned, 0);
        TripHistoryEntry pending = TripHistoryEntry.ofFinished(trip, returned, 3100);

        assertThat(settled.status()).isEqualTo(TripHistoryEntry.Status.FINISHED);
        assertThat(settled.duration()).isEqualTo(Duration.ofMinutes(600));
        assertThat(settled.charge().unlockFeeCents()).isEqualTo(100);
        assertThat(settled.charge().timeCents()).isEqualTo(3000);
        assertThat(settled.charge().surchargeCents()).isEqualTo(2500);
        assertThat(settled.hasPendingCharge()).isFalse();
        assertThat(pending.hasPendingCharge()).isTrue();
        assertThat(pending.pendingCents()).isEqualTo(3100);
    }

    @ParameterizedTest(name = "viagem em curso há {0} s: desbloqueio {1}, tempo {2}, sobretaxa {3}")
    @CsvSource({
            "0, 100, 0, 0",
            "1800, 100, 150, 0",
            "14700, 100, 1225, 0",
            "14760, 100, 1230, 10"
    })
    void anOngoingTripPricesElapsedTimeWithoutPendingAmount(long seconds, long unlockCents, long timeCents,
                                                             long surchargeCents) {
        Trip trip = TripFixtures.withoutDestination("B-03", MARTA);

        TripHistoryEntry entry = TripHistoryEntry.ofOngoing(trip, trip.startedAt().plusSeconds(seconds),
                FareFixtures.CONTRACT_V1);

        assertThat(entry.status()).isEqualTo(TripHistoryEntry.Status.IN_PROGRESS);
        assertThat(entry.duration()).isEqualTo(Duration.ofSeconds(seconds));
        assertThat(entry.tripReturn()).isNull();
        assertThat(entry.pendingCents()).isZero();
        assertThat(entry.hasPendingCharge()).isFalse();
        assertThat(entry.charge().unlockFeeCents()).isEqualTo(unlockCents);
        assertThat(entry.charge().timeCents()).isEqualTo(timeCents);
        assertThat(entry.charge().surchargeCents()).isEqualTo(surchargeCents);
    }

    @Test
    void anOngoingTripClampsNegativeElapsedTimeToZero() {
        Trip trip = TripFixtures.withoutDestination("B-03", MARTA);

        TripHistoryEntry entry = TripHistoryEntry.ofOngoing(trip, trip.startedAt().minusSeconds(15),
                FareFixtures.CONTRACT_V1);

        assertThat(entry.duration()).isEqualTo(Duration.ZERO);
        assertThat(entry.charge().totalCents()).isEqualTo(100);
    }

    @Test
    void invalidHistoryEntriesAreRejected() {
        Trip trip = TripFixtures.withoutDestination("B-03", MARTA);
        TripReturn returned = TripReturn.of(trip.id(), trip.startedAt(), "praia-da-ribeira",
                trip.startedAt().plus(Duration.ofMinutes(5)), 1, FareFixtures.CONTRACT_V1);
        TripReturn otherTripReturn = TripReturn.of(UUID.randomUUID(), trip.startedAt(), "praia-da-ribeira",
                trip.startedAt().plus(Duration.ofMinutes(5)), 1, FareFixtures.CONTRACT_V1);

        assertThatThrownBy(() -> TripHistoryEntry.ofFinished(trip, returned, -1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> TripHistoryEntry.ofFinished(trip, otherTripReturn, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new TripHistoryEntry(trip, TripHistoryEntry.Status.FINISHED, Duration.ofMinutes(1),
                returned.charge(), null, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new TripHistoryEntry(trip, TripHistoryEntry.Status.IN_PROGRESS, Duration.ofMinutes(1),
                returned.charge(), returned, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new TripHistoryEntry(trip, TripHistoryEntry.Status.IN_PROGRESS,
                Duration.ofSeconds(-1), returned.charge(), null, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> TripHistoryEntry.ofOngoing(trip, (Instant) null, FareFixtures.CONTRACT_V1))
                .isInstanceOf(NullPointerException.class);
    }
}
