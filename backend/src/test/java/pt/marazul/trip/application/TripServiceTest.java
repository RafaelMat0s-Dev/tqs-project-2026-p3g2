package pt.marazul.trip.application;

import org.junit.jupiter.api.Test;
import pt.marazul.trip.domain.FareFixtures;
import pt.marazul.trip.domain.Trip;
import pt.marazul.trip.domain.TripFixtures;
import pt.marazul.trip.domain.TripHistoryEntry;
import pt.marazul.trip.domain.TripReturn;
import pt.marazul.trip.infrastructure.InMemoryTripRepository;
import pt.marazul.trip.infrastructure.InMemoryTripReturnRepository;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TripServiceTest {
    private static final Instant NOW = TripFixtures.STARTED_AT.plus(Duration.ofMinutes(30));

    private final InMemoryTripRepository trips = new InMemoryTripRepository();
    private final InMemoryTripReturnRepository returns = new InMemoryTripReturnRepository();
    private final Map<UUID, TripSettlement> settlements = new HashMap<>();
    private final FakeReservationPort reservations = new FakeReservationPort();
    private final TripService service = new TripService(trips, returns,
            new TripPaymentPort() {
                @Override
                public Optional<TripSettlement> settlementOf(UUID tripId) {
                    return Optional.ofNullable(settlements.get(tripId));
                }

                @Override
                public Map<UUID, TripSettlement> settlementsOfGuest(String guestId) {
                    Map<UUID, TripSettlement> byGuest = new HashMap<>();
                    for (Trip trip : trips.findByGuest(guestId)) {
                        TripSettlement settlement = settlements.get(trip.id());
                        if (settlement != null) {
                            byGuest.put(trip.id(), settlement);
                        }
                    }
                    return byGuest;
                }
            },
            reservations,
            version -> FareFixtures.CONTRACT_V1,
            Clock.fixed(NOW, ZoneOffset.UTC));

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
        TripSettlement settlement = new TripSettlement(2500, 2500, 0, 3100, TripSettlement.Status.PENDING, false, 3100);
        settlements.put(tripId, settlement);

        assertThat(service.settlementOf(tripId)).contains(settlement);
        assertThat(service.settlementOf(UUID.randomUUID())).isEmpty();
    }

    @Test
    void listsFinishedAndOngoingTripsOfTheAuthenticatedGuestWithPendingCharges() {
        Trip first = trips.save(new Trip(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), "B-01", "marta",
                TripFixtures.STARTED_AT.minus(Duration.ofHours(12)), TripFixtures.HUB, null, null, null));
        Trip second = trips.save(new Trip(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), "B-02", "marta",
                TripFixtures.STARTED_AT.minus(Duration.ofHours(3)), TripFixtures.HUB, null, null, null));
        Trip ongoing = trips.save(TripFixtures.withoutDestination("B-03", "marta"));
        trips.save(TripFixtures.withoutDestination("B-04", "pedro"));

        returns.save(TripReturn.of(first.id(), first.startedAt(), "hotel-alvina-mar",
                first.startedAt().plus(Duration.ofMinutes(30)), 1, FareFixtures.CONTRACT_V1));
        returns.save(TripReturn.of(second.id(), second.startedAt(), "praia-da-ribeira",
                second.startedAt().plus(Duration.ofMinutes(600)), 1, FareFixtures.CONTRACT_V1));
        settlements.put(first.id(), new TripSettlement(2500, 250, 2250, 0, TripSettlement.Status.CAPTURED, false, 0));
        settlements.put(second.id(), new TripSettlement(2500, 2500, 0, 3100, TripSettlement.Status.PENDING, false, 3100));

        List<TripService.TripHistoryItem> history = service.listForGuest("marta", null, true);

        assertThat(history).hasSize(3);
        assertThat(history.get(0).entry().trip().id()).isEqualTo(ongoing.id());
        assertThat(history.get(0).entry().status()).isEqualTo(TripHistoryEntry.Status.IN_PROGRESS);
        assertThat(history.get(0).entry().duration()).isEqualTo(Duration.ofMinutes(30));
        assertThat(history.get(0).entry().charge().totalCents()).isEqualTo(250);

        assertThat(history.get(1).entry().trip().id()).isEqualTo(second.id());
        assertThat(history.get(1).entry().status()).isEqualTo(TripHistoryEntry.Status.FINISHED);
        assertThat(history.get(1).entry().pendingCents()).isEqualTo(3100);

        assertThat(history.get(2).entry().trip().id()).isEqualTo(first.id());
        assertThat(history.get(2).entry().pendingCents()).isZero();
    }

    @Test
    void requestingAnotherGuestsHistoryIsForbidden() {
        assertThatThrownBy(() -> service.listForGuest("marta", "pedro", true))
                .isInstanceOf(NotTheGuestsHistory.class);
        assertThatThrownBy(() -> service.listForGuest("marta", null, false))
                .isInstanceOf(NotTheGuestsHistory.class);
    }

    @Test
    void emptyHistoryReturnsEmptyList() {
        assertThat(service.listForGuest("marta", "marta", true)).isEmpty();
    }
}
