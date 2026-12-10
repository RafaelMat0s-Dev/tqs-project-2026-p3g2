package pt.marazul.trip.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.marazul.trip.domain.PickupWindow;
import pt.marazul.trip.domain.Trip;
import pt.marazul.trip.domain.TripRuleViolation;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Service
public class UnlockService {
    private final ReservationPort reservations;
    private final PickupWindowPort contract;
    private final TripRepository trips;
    private final FleetVehiclePort fleet;
    private final DestinationPort destinations;
    private final AutonomyPort autonomy;
    private final Clock clock;

    public UnlockService(ReservationPort reservations, PickupWindowPort contract, TripRepository trips,
                         FleetVehiclePort fleet, DestinationPort destinations, AutonomyPort autonomy, Clock clock) {
        this.reservations = reservations;
        this.contract = contract;
        this.trips = trips;
        this.fleet = fleet;
        this.destinations = destinations;
        this.autonomy = autonomy;
        this.clock = clock;
    }

    @Transactional(noRollbackFor = TripRuleViolation.class)
    public Trip unlock(UUID reservationId, String guestId, String destinationCode) {
        requireKnown(destinationCode);
        ReservationSnapshot reservation = reservations.find(reservationId)
                .filter(r -> r.state() == ReservationSnapshot.State.RESERVED || r.state() == ReservationSnapshot.State.EXPIRED)
                .orElseThrow(() -> new ReservationNotFound(reservationId));
        if (!reservation.guestId().equals(guestId)) {
            throw new NotTheGuestsReservation();
        }
        PickupWindow window = new PickupWindow(reservation.startsAt(), contract.pickupWindow());
        Instant now = clock.instant();
        if (reservation.state() == ReservationSnapshot.State.EXPIRED) {
            throw window.closed();
        }
        if (window.isNotYetOpenAt(now)) {
            throw window.notYetOpen(clock.getZone());
        }
        if (!window.allowsUnlockAt(now)) {
            reservations.expire(reservationId);
            throw window.closed();
        }
        FleetVehiclePort.TripVehicle vehicle = fleet.find(reservation.vehicleId())
                .orElseThrow(() -> new IllegalStateException("A bicicleta da reserva " + reservationId + " não existe na frota."));
        BigDecimal returnRequired = returnRequirement(destinationCode, vehicle.baseHubCode()).orElse(null);
        reservations.markUnlocked(reservationId);
        return trips.save(new Trip(UUID.randomUUID(), reservationId, reservation.vehicleId(), vehicle.code(), guestId, now,
                vehicle.baseHubCode(), destinationCode, returnRequired, null));
    }

    private void requireKnown(String destinationCode) {
        if (destinationCode != null && !destinations.exists(destinationCode)) {
            throw new UnknownDestination();
        }
    }

    private Optional<BigDecimal> returnRequirement(String destinationCode, String originHubCode) {
        return destinationCode == null ? Optional.empty() : autonomy.returnRequirement(destinationCode, originHubCode);
    }
}
