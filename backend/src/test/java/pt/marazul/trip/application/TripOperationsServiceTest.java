package pt.marazul.trip.application;

import org.junit.jupiter.api.Test;
import pt.marazul.trip.domain.Trip;
import pt.marazul.trip.domain.TripFixtures;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class TripOperationsServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-09T20:00:00Z");

    @Test
    void theCoordinatorSeesHowLongEachTripHasBeenInProgress() {
        Trip tenHours = TripFixtures.tripStartedAt(NOW.minus(Duration.ofHours(10)));
        Trip tenMinutes = TripFixtures.tripStartedAt(NOW.minus(Duration.ofMinutes(10)));
        InProgressTripsPort port = () -> List.of(tenHours, tenMinutes);

        List<TripOperationsService.TripInProgress> inProgress = new TripOperationsService(port, null,
                Clock.fixed(NOW, ZoneId.of("Europe/Lisbon"))).inProgress();

        assertThat(inProgress).extracting(TripOperationsService.TripInProgress::trip).containsExactly(tenHours, tenMinutes);
        assertThat(inProgress).extracting(TripOperationsService.TripInProgress::elapsed)
                .containsExactly(Duration.ofHours(10), Duration.ofMinutes(10));
    }

    @Test
    void withoutTripsInProgressTheListIsEmpty() {
        assertThat(new TripOperationsService(List::of, null, Clock.fixed(NOW, ZoneId.of("Europe/Lisbon"))).inProgress())
                .isEmpty();
    }
}
