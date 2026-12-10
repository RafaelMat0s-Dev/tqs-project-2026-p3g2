package pt.marazul.booking.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

public record Reservation(UUID id, UUID vehicleId, String guestId, Instant startsAt, Instant expiresAt, Instant endsAt,
                          Status status, long depositCents, String paymentAuthorizationId, int contractVersion,
                          Instant cancelledAt) {
    public static final String LIFECYCLE_RULE = "RESERVATION_LIFECYCLE";

    public enum Status { RESERVED, CONVERTED, EXPIRED, CANCELLED, COMPLETED }

    public Reservation(UUID id, UUID vehicleId, String guestId, Instant startsAt, Instant expiresAt, Instant endsAt,
                       Status status, long depositCents, String paymentAuthorizationId, int contractVersion) {
        this(id, vehicleId, guestId, startsAt, expiresAt, endsAt, status, depositCents, paymentAuthorizationId,
                contractVersion, null);
    }

    public static Reservation immediate(UUID id, UUID vehicleId, String guestId, Instant now, Duration pickupWindow,
                                        Duration maxDuration, long depositCents, int contractVersion) {
        return scheduled(id, vehicleId, guestId, now, pickupWindow, maxDuration, depositCents, contractVersion);
    }

    public static Reservation scheduled(UUID id, UUID vehicleId, String guestId, Instant startsAt, Duration pickupWindow,
                                        Duration maxDuration, long depositCents, int contractVersion) {
        ReservationPeriod period = ReservationPeriod.starting(startsAt, maxDuration);
        return new Reservation(id, vehicleId, guestId, period.startsAt(), startsAt.plus(pickupWindow), period.endsAt(),
                Status.RESERVED, depositCents, null, contractVersion);
    }

    public Reservation withAuthorization(String authorizationId) {
        return new Reservation(id, vehicleId, guestId, startsAt, expiresAt, endsAt, status, depositCents, authorizationId,
                contractVersion, cancelledAt);
    }

    public Reservation withStatus(Status newStatus) {
        return new Reservation(id, vehicleId, guestId, startsAt, expiresAt, endsAt, newStatus, depositCents,
                paymentAuthorizationId, contractVersion, cancelledAt);
    }

    public ReservationPeriod period() {
        return new ReservationPeriod(startsAt, endsAt);
    }

    public boolean occupiesCalendar() {
        return status == Status.RESERVED || status == Status.CONVERTED;
    }

    public boolean holdsVehicleAt(Instant now) {
        return status == Status.RESERVED && period().hasStartedAt(now);
    }

    public Reservation cancelBy(String requesterId, Instant now) {
        if (!guestId.equals(requesterId)) {
            throw new NotReservationOwner();
        }
        if (status != Status.RESERVED || now.isAfter(expiresAt)) {
            throw new ReservationLifecycleConflict(
                    "Só é possível cancelar uma reserva que ainda não foi levantada e está dentro do prazo.");
        }
        return new Reservation(id, vehicleId, guestId, startsAt, expiresAt, endsAt, Status.CANCELLED, depositCents,
                paymentAuthorizationId, contractVersion, now);
    }

    public Reservation complete() {
        if (status != Status.CONVERTED) {
            throw new ReservationLifecycleConflict("Só é possível concluir uma reserva cuja viagem está em curso.");
        }
        return withStatus(Status.COMPLETED);
    }

    public Reservation cancelBySystem(Instant now) {
        if (status != Status.RESERVED) {
            throw new ReservationLifecycleConflict("Só é possível cancelar uma reserva confirmada.");
        }
        return new Reservation(id, vehicleId, guestId, startsAt, expiresAt, endsAt, Status.CANCELLED, depositCents,
                paymentAuthorizationId, contractVersion, now);
    }
}
