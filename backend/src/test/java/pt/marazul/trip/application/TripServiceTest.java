package pt.marazul.trip.application;

import org.junit.jupiter.api.Test;
import pt.marazul.trip.domain.Trip;
import pt.marazul.trip.domain.TripFixtures;
import pt.marazul.trip.infrastructure.InMemoryTripRepository;
import pt.marazul.trip.infrastructure.InMemoryTripReturnRepository;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TripServiceTest {
    private final InMemoryTripRepository trips = new InMemoryTripRepository();
    private final InMemoryTripReturnRepository returns = new InMemoryTripReturnRepository();
    private final Map<UUID, TripSettlement> settlements = new HashMap<>();
    private final TripService service = new TripService(trips, returns,
            tripId -> Optional.ofNullable(settlements.get(tripId)));

    @Test
    void theGuestWhoStartedTheTripFindsIt() {
        Trip trip = trips.save(TripFixtures.toViewpoint("B-17", "marta"));

        assertThat(service.find(trip.id(), "marta")).isEqualTo(trip);
    }

    @Test
    void anotherGuestsTripLooksLikeAnUnknownOne() {
        Trip trip = trips.save(TripFixtures.toViewpoint("B-17", "marta"));

        assertThatThrownBy(() -> service.find(trip.id(), "pedro")).isInstanceOf(TripNotFound.class);
    }

    @Test
    void anUnknownTripIsNotFound() {
        assertThatThrownBy(() -> service.find(UUID.randomUUID(), "marta")).isInstanceOf(TripNotFound.class);
    }

    @Test
    void theSettlementOfAReturnedTripComesFromThePayments() {
        UUID tripId = UUID.randomUUID();
        TripSettlement settlement = new TripSettlement(2500, 2500, 0, 3100, TripSettlement.Status.PENDING, false);
        settlements.put(tripId, settlement);

        assertThat(service.settlementOf(tripId)).contains(settlement);
        assertThat(service.settlementOf(UUID.randomUUID())).isEmpty();
    }
}
