package pt.marazul.trip.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.marazul.shared.domain.BusinessRuleConflict;
import pt.marazul.trip.domain.ReturnPolicy;
import pt.marazul.trip.domain.TripReturn;

import java.time.Clock;
import java.util.UUID;

@Service
public class ReturnService {
    public static final String TRIP_ALREADY_RETURNED = "TRIP_ALREADY_RETURNED";
    private static final Logger log = LoggerFactory.getLogger(ReturnService.class);

    private final ReturnableTripPort trips;
    private final TripReturnRepository returns;
    private final ReservationPort reservations;
    private final ReturnHubPort hubs;
    private final FarePort fares;
    private final VehicleReturnPort vehicles;
    private final TripEventsPort events;
    private final ReturnPolicy policy;
    private final Clock clock;

    public ReturnService(ReturnableTripPort trips, TripReturnRepository returns, ReservationPort reservations,
                         ReturnHubPort hubs, FarePort fares, VehicleReturnPort vehicles, TripEventsPort events,
                         ReturnPolicy policy, Clock clock) {
        this.trips = trips;
        this.returns = returns;
        this.reservations = reservations;
        this.hubs = hubs;
        this.fares = fares;
        this.vehicles = vehicles;
        this.events = events;
        this.policy = policy;
        this.clock = clock;
    }

    @Transactional
    public TripReturn returnTrip(UUID tripId, String guestId, String hubCode) {
        ReturnableTripPort.ReturnableTrip trip = trips.lockForReturn(tripId)
                .filter(found -> found.guestId().equals(guestId))
                .orElseThrow(() -> new ReturnTripNotFound(tripId));
        if (returns.existsFor(tripId)) {
            throw new BusinessRuleConflict(TRIP_ALREADY_RETURNED, "Esta viagem já foi devolvida.");
        }
        ReservationSnapshot reservation = reservations.find(trip.reservationId())
                .orElseThrow(() -> new IllegalStateException("A viagem " + tripId + " não tem reserva."));
        ReturnHubPort.ReturnHub hub = hubs.lockForReturn(hubCode).orElseThrow(() -> new ReturnHubNotFound(hubCode));
        if (!hub.acceptsReturns() || hub.freeDocks() <= 0) {
            log.atInfo().addKeyValue("tripId", tripId).addKeyValue("hub", hubCode)
                    .addKeyValue("rule", ReturnRefused.HUB_CAPACITY_RULE).log("Devolução recusada");
            throw hubs.nearestWithFreeDocks(hubCode, policy.alternativeHubRadiusMeters())
                    .map(alternative -> ReturnRefused.withAlternative(hub.name(), alternative))
                    .orElseGet(() -> ReturnRefused.withoutAlternative(hub.name(), policy.operatorContact()));
        }
        int contractVersion = reservation.contractVersion();
        TripReturn tripReturn = TripReturn.of(trip.id(), trip.startedAt(), hub.code(), clock.instant(), contractVersion,
                fares.forContractVersion(contractVersion));
        returns.save(tripReturn);
        vehicles.parkAt(trip.vehicleId(), hub.code());
        reservations.complete(reservation.id());
        events.tripEnded(trip, tripReturn);
        log.atInfo().addKeyValue("tripId", tripId).addKeyValue("hub", hub.code())
                .addKeyValue("chargeCents", tripReturn.chargeCents()).log("Viagem terminada");
        return tripReturn;
    }
}
