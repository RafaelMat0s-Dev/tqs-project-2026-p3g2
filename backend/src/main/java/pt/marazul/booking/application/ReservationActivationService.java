package pt.marazul.booking.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import pt.marazul.booking.domain.Reservation;
import pt.marazul.booking.domain.Vehicle;

import java.time.Instant;

@Service
public class ReservationActivationService {
    private static final Logger log = LoggerFactory.getLogger(ReservationActivationService.class);

    private final ReservationRepository reservations;
    private final VehicleRepository vehicles;
    private final BookingMetrics metrics;

    public ReservationActivationService(ReservationRepository reservations, VehicleRepository vehicles, BookingMetrics metrics) {
        this.reservations = reservations;
        this.vehicles = vehicles;
        this.metrics = metrics;
    }

    public int activateDue(Instant now) {
        int activated = 0;
        for (Reservation reservation : reservations.findReservedStartingAtOrBefore(now)) {
            if (activate(reservation)) {
                activated++;
            }
        }
        return activated;
    }

    public boolean activate(Reservation reservation) {
        Vehicle vehicle = vehicles.findById(reservation.vehicleId()).orElse(null);
        if (vehicle != null && vehicle.status() == Vehicle.Status.AVAILABLE) {
            vehicles.save(vehicle.withStatus(Vehicle.Status.RESERVED));
            metrics.activated();
            return true;
        }
        if (vehicle == null || vehicle.status() != Vehicle.Status.RESERVED) {
            metrics.activationSkipped();
            log.atWarn()
                    .addKeyValue("reservationId", reservation.id())
                    .addKeyValue("vehicleId", reservation.vehicleId())
                    .addKeyValue("vehicleStatus", vehicle == null ? "UNKNOWN" : vehicle.status())
                    .log("reservation could not activate its vehicle");
        }
        return false;
    }
}
