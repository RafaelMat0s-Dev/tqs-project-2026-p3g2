package pt.marazul.trip.infrastructure;

import org.springframework.stereotype.Component;
import pt.marazul.trip.application.ReturnableTripPort;

import java.util.Optional;
import java.util.UUID;

@Component
class JpaReturnableTrips implements ReturnableTripPort {
    private final TripJpaRepository jpa;

    JpaReturnableTrips(TripJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public Optional<ReturnableTrip> lockForReturn(UUID tripId) {
        return jpa.findForUpdate(tripId).map(TripEntity::toDomain).map(trip -> new ReturnableTrip(trip.id(),
                trip.reservationId(), trip.guestId(), trip.vehicleId(), trip.startedAt()));
    }
}
