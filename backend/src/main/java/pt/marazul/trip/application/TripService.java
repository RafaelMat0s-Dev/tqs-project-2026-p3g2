package pt.marazul.trip.application;

import org.springframework.stereotype.Service;
import pt.marazul.trip.domain.Trip;

import java.util.UUID;

@Service
public class TripService {
    private final TripRepository trips;

    public TripService(TripRepository trips) {
        this.trips = trips;
    }

    public Trip find(UUID tripId, String guestId) {
        return trips.findById(tripId)
                .filter(trip -> trip.isOwnedBy(guestId))
                .orElseThrow(() -> new TripNotFound(tripId));
    }
}
