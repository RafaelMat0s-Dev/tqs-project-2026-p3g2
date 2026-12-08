package pt.marazul.booking.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.spi.LoggingEventBuilder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.marazul.booking.domain.Reservation;
import pt.marazul.booking.domain.Vehicle;

import java.util.Collection;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class ReservationActivationService {
    private static final Logger log = LoggerFactory.getLogger(ReservationActivationService.class);

    private final ReservationRepository reservations;
    private final VehicleRepository vehicles;
    private final BookingMetrics metrics;
    private final Set<UUID> warned = ConcurrentHashMap.newKeySet();

    public ReservationActivationService(ReservationRepository reservations, VehicleRepository vehicles, BookingMetrics metrics) {
        this.reservations = reservations;
        this.vehicles = vehicles;
        this.metrics = metrics;
    }

    @Transactional
    public boolean activateDue(UUID reservationId) {
        Reservation seen = reservations.findById(reservationId).orElse(null);
        if (seen == null) {
            return false;
        }
        reservations.lockVehicle(seen.vehicleId());
        return reservations.findById(reservationId)
                .filter(reservation -> reservation.status() == Reservation.Status.RESERVED)
                .map(this::activate)
                .orElse(false);
    }

    public void forgetResolved(Collection<UUID> stillDue) {
        warned.retainAll(stillDue);
    }

    public boolean activate(Reservation reservation) {
        Vehicle vehicle = vehicles.findById(reservation.vehicleId()).orElse(null);
        if (vehicle != null && vehicle.status() == Vehicle.Status.AVAILABLE) {
            vehicles.save(vehicle.withStatus(Vehicle.Status.RESERVED));
            warned.remove(reservation.id());
            metrics.activated();
            return true;
        }
        if (vehicle == null || vehicle.status() != Vehicle.Status.RESERVED) {
            metrics.activationSkipped();
            LoggingEventBuilder event = warned.add(reservation.id()) ? log.atWarn() : log.atDebug();
            event.addKeyValue("reservationId", reservation.id())
                    .addKeyValue("vehicleId", reservation.vehicleId())
                    .addKeyValue("vehicleStatus", vehicle == null ? "UNKNOWN" : vehicle.status())
                    .log("A reserva não conseguiu ativar a bicicleta");
        }
        return false;
    }
}
