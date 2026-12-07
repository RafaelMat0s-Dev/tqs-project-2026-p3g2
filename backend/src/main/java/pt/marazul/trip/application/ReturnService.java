package pt.marazul.trip.application;

import org.springframework.transaction.annotation.Transactional;
import pt.marazul.shared.domain.BusinessRuleConflict;
import pt.marazul.trip.domain.ReturnPolicy;
import pt.marazul.trip.domain.TripReturn;

import java.time.Clock;
import java.util.UUID;

/**
 * Devolução de uma viagem num hub com doca livre (BR10, BR12).
 * Ainda sem {@code @Service}: passa a bean quando existirem os adaptadores das portas (depois do PR #50).
 */
public class ReturnService {
    public static final String TRIP_ALREADY_RETURNED = "TRIP_ALREADY_RETURNED";

    private final ReturnableTripPort trips;
    private final TripReturnRepository returns;
    private final ReturnHubPort hubs;
    private final FarePort fares;
    private final VehicleReturnPort vehicles;
    private final TripEventsPort events;
    private final ReturnPolicy policy;
    private final Clock clock;

    public ReturnService(ReturnableTripPort trips, TripReturnRepository returns, ReturnHubPort hubs, FarePort fares,
                         VehicleReturnPort vehicles, TripEventsPort events, ReturnPolicy policy, Clock clock) {
        this.trips = trips;
        this.returns = returns;
        this.hubs = hubs;
        this.fares = fares;
        this.vehicles = vehicles;
        this.events = events;
        this.policy = policy;
        this.clock = clock;
    }

    @Transactional
    public TripReturn returnTrip(UUID tripId, String guestId, String hubCode) {
        ReturnableTripPort.ReturnableTrip trip = trips.find(tripId)
                .filter(found -> found.guestId().equals(guestId))
                .orElseThrow(() -> new ReturnTripNotFound(tripId));
        if (returns.existsFor(tripId)) {
            throw new BusinessRuleConflict(TRIP_ALREADY_RETURNED, "Esta viagem já foi devolvida.");
        }
        ReturnHubPort.ReturnHub hub = hubs.lockForReturn(hubCode).orElseThrow(() -> new ReturnHubNotFound(hubCode));
        if (!hub.acceptsReturns() || hub.freeDocks() <= 0) {
            throw hubs.nearestWithFreeDocks(hubCode, policy.alternativeHubRadiusMeters())
                    .map(alternative -> ReturnRefused.withAlternative(hub.name(), alternative))
                    .orElseGet(() -> ReturnRefused.withoutAlternative(hub.name(), policy.operatorContact()));
        }
        TripReturn tripReturn = TripReturn.of(trip.id(), trip.startedAt(), hub.code(), clock.instant(), fares.current());
        returns.save(tripReturn);
        vehicles.parkAt(trip.vehicleId(), hub.code());
        events.tripEnded(tripReturn);
        return tripReturn;
    }
}
