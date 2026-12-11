package pt.marazul.trip.domain;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GuestTripHistoryTest {
    private static final String MARTA = UUID.randomUUID().toString();

    @Test
    void aggregatesFinishedOngoingAndPendingTrips() {
        Trip first = TripFixtures.withoutDestination("B-01", MARTA);
        Trip second = TripFixtures.withoutDestination("B-02", MARTA);
        Trip ongoing = TripFixtures.withoutDestination("B-03", MARTA);
        TripReturn firstReturn = TripReturn.of(first.id(), first.startedAt(), "hotel-alvina-mar",
                first.startedAt().plus(Duration.ofMinutes(20)), 1, FareFixtures.CONTRACT_V1);
        TripReturn secondReturn = TripReturn.of(second.id(), second.startedAt(), "praia-da-ribeira",
                second.startedAt().plus(Duration.ofMinutes(600)), 1, FareFixtures.CONTRACT_V1);

        TripHistoryEntry settledEntry = TripHistoryEntry.ofFinished(first, firstReturn, 0);
        TripHistoryEntry pendingEntry = TripHistoryEntry.ofFinished(second, secondReturn, 3100);
        TripHistoryEntry ongoingEntry = TripHistoryEntry.ofOngoing(ongoing, ongoing.startedAt().plusSeconds(600),
                FareFixtures.CONTRACT_V1);

        GuestTripHistory history = GuestTripHistory.of(List.of(ongoingEntry, pendingEntry, settledEntry));

        assertThat(history.entries()).containsExactly(ongoingEntry, pendingEntry, settledEntry);
        assertThat(history.ongoingCount()).isEqualTo(1);
        assertThat(history.finishedCount()).isEqualTo(2);
        assertThat(history.totalPendingCents()).isEqualTo(3100);
        assertThat(history.hasPendingCharges()).isTrue();
        assertThat(history.pendingEntries()).containsExactly(pendingEntry);
    }

    @Test
    void emptyHistoryHasZeroPendingAndCounts() {
        GuestTripHistory history = GuestTripHistory.of(List.of());

        assertThat(history.entries()).isEmpty();
        assertThat(history.ongoingCount()).isZero();
        assertThat(history.finishedCount()).isZero();
        assertThat(history.totalPendingCents()).isZero();
        assertThat(history.hasPendingCharges()).isFalse();
        assertThat(history.pendingEntries()).isEmpty();
    }

    @Test
    void rejectsNullEntries() {
        assertThatThrownBy(() -> GuestTripHistory.of(null)).isInstanceOf(NullPointerException.class);
    }
}
