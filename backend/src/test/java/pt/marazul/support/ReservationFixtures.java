package pt.marazul.support;

import pt.marazul.booking.application.ReservationRepository;
import pt.marazul.booking.application.VehicleRepository;
import pt.marazul.booking.domain.Reservation;
import pt.marazul.booking.domain.Vehicle;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/** Reserva ativa a começar em {@code start} (a janela de levantamento conta a partir daí), sem passar pelo relógio. */
public final class ReservationFixtures {
    private ReservationFixtures() { }

    public static Reservation stored(ReservationRepository reservations, Reservation reservation) {
        reservations.update(reservation);
        return reservation;
    }

    public static UUID reserved(ReservationRepository reservations, VehicleRepository vehicles, UUID vehicleId, String guestId,
                                Instant start) {
        Reservation reservation = reservations.insert(new Reservation(UUID.randomUUID(), vehicleId, guestId, start,
                start.plus(Duration.ofMinutes(15)), start.plus(Duration.ofMinutes(240)), Reservation.Status.RESERVED, 2500,
                "sim_" + UUID.randomUUID(), 1));
        vehicles.findById(vehicleId).ifPresent(vehicle -> vehicles.save(vehicle.withStatus(Vehicle.Status.RESERVED)));
        return reservation.id();
    }
}
