package pt.marazul.trip.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class TripTest {
    private static final Instant ISSUED_AT = Instant.parse("2026-12-01T15:20:00Z");

    @Test
    void aNewTripHasNoReturnWarning() {
        assertThat(TripFixtures.toViewpoint("B-17", "marta").returnWarning()).isNull();
        assertThat(TripFixtures.toViewpoint("B-17", "marta").hasReturnWarning()).isFalse();
    }

    @Test
    void theReturnWarningIsAddedWithoutChangingTheRest() {
        Trip trip = TripFixtures.toViewpoint("B-17", "marta");

        Trip warned = trip.withReturnWarning(new ReturnWarning(ISSUED_AT, 24));

        assertThat(warned.hasReturnWarning()).isTrue();
        assertThat(warned.returnWarning()).isEqualTo(new ReturnWarning(ISSUED_AT, 24));
        assertThat(warned).usingRecursiveComparison().ignoringFields("returnWarning").isEqualTo(trip);
        assertThat(trip.returnWarning()).isNull();
    }

    @Test
    void onlyTheGuestWhoStartedTheTripOwnsIt() {
        Trip trip = TripFixtures.toViewpoint("B-17", "marta");

        assertThat(trip.isOwnedBy("marta")).isTrue();
        assertThat(trip.isOwnedBy("pedro")).isFalse();
    }
}
