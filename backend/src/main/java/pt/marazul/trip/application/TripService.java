package pt.marazul.trip.application;

import org.springframework.stereotype.Service;
import pt.marazul.trip.domain.Trip;
import pt.marazul.trip.domain.TripReturn;

import java.util.Optional;
import java.util.UUID;

@Service
public class TripService {
    private final TripRepository trips;
    private final TripReturnRepository returns;
    private final TripPaymentPort payments;

    public TripService(TripRepository trips, TripReturnRepository returns, TripPaymentPort payments) {
        this.trips = trips;
        this.returns = returns;
        this.payments = payments;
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
}
