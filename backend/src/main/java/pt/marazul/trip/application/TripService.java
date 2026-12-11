package pt.marazul.trip.application;

import org.springframework.stereotype.Service;
import pt.marazul.trip.domain.Fare;
import pt.marazul.trip.domain.Trip;
import pt.marazul.trip.domain.TripHistoryEntry;
import pt.marazul.trip.domain.TripReturn;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
public class TripService {
    private static final int DEFAULT_CONTRACT_VERSION = 1;

    private final TripRepository trips;
    private final TripReturnRepository returns;
    private final TripPaymentPort payments;
    private final ReservationPort reservations;
    private final FarePort fares;
    private final Clock clock;

    public TripService(TripRepository trips, TripReturnRepository returns, TripPaymentPort payments,
                       ReservationPort reservations, FarePort fares, Clock clock) {
        this.trips = trips;
        this.returns = returns;
        this.payments = payments;
        this.reservations = reservations;
        this.fares = fares;
        this.clock = clock;
    }

    public Trip find(UUID tripId, String guestId) {
        return trips.findById(tripId)
                .filter(trip -> trip.isOwnedBy(guestId))
                .orElseThrow(() -> new TripNotFound(tripId));
    }

    public Optional<TripReturn> returnOf(UUID tripId) {
        return returns.findByTripId(tripId);
    }

    public Optional<TripSettlement> settlementOf(UUID tripId) {
        return payments.settlementOf(tripId);
    }

    public TripHistoryItem describe(Trip trip) {
        TripReturn tripReturn = returns.findByTripId(trip.id()).orElse(null);
        if (tripReturn != null) {
            TripSettlement settlement = payments.settlementOf(trip.id()).orElse(null);
            long pendingCents = settlement == null ? 0 : settlement.pendingCents();
            return new TripHistoryItem(TripHistoryEntry.ofFinished(trip, tripReturn, pendingCents), settlement);
        }
        return new TripHistoryItem(TripHistoryEntry.ofOngoing(trip, clock.instant(), fareFor(trip)), null);
    }

    public List<TripHistoryItem> listForGuest(String authenticatedGuestId, String requestedGuestId, boolean mine) {
        if (!mine || (requestedGuestId != null && !requestedGuestId.isBlank()
                && !requestedGuestId.equals(authenticatedGuestId))) {
            throw new NotTheGuestsHistory();
        }
        List<Trip> guestTrips = trips.findByGuest(authenticatedGuestId);
        if (guestTrips.isEmpty()) {
            return List.of();
        }
        List<UUID> tripIds = guestTrips.stream().map(Trip::id).toList();
        Map<UUID, TripReturn> tripReturns = returns.findByTripIds(tripIds);
        Map<UUID, TripSettlement> settlements = payments.settlementsOfGuest(authenticatedGuestId);
        Instant now = clock.instant();
        return guestTrips.stream()
                .map(trip -> toItem(trip, tripReturns.get(trip.id()), settlements.get(trip.id()), now))
                .toList();
    }

    private TripHistoryItem toItem(Trip trip, TripReturn tripReturn, TripSettlement settlement, Instant now) {
        if (tripReturn != null) {
            long pendingCents = settlement == null ? 0 : settlement.pendingCents();
            return new TripHistoryItem(TripHistoryEntry.ofFinished(trip, tripReturn, pendingCents), settlement);
        }
        return new TripHistoryItem(TripHistoryEntry.ofOngoing(trip, now, fareFor(trip)), null);
    }

    private Fare fareFor(Trip trip) {
        int version = reservations.find(trip.reservationId())
                .map(ReservationSnapshot::contractVersion)
                .orElse(DEFAULT_CONTRACT_VERSION);
        return fares.forContractVersion(version);
    }

    public record TripHistoryItem(TripHistoryEntry entry, TripSettlement settlement) { }
}
