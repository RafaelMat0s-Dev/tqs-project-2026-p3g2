package pt.marazul.booking.infrastructure;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import pt.marazul.booking.domain.Reservation;

@Entity
@Table(name = "booking_reservation")
public class ReservationEntity {
    @Id
    private UUID id;
    @Column(name = "vehicle_id", nullable = false)
    private UUID vehicleId;
    @Column(name = "guest_id", nullable = false)
    private String guestId;
    @Column(name = "starts_at", nullable = false)
    private Instant startsAt;
    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;
    @Column(name = "ends_at", nullable = false)
    private Instant endsAt;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Reservation.Status status;
    @Column(name = "deposit_cents", nullable = false)
    private long depositCents;
    @Column(name = "payment_authorization_id")
    private String paymentAuthorizationId;
    @Column(name = "contract_version", nullable = false)
    private int contractVersion;
    @Column(name = "cancelled_at")
    private Instant cancelledAt;
    @Column(name = "created_at", insertable = false, updatable = false)
    private Instant createdAt;

    protected ReservationEntity() { }

    ReservationEntity(Reservation r) {
        id = r.id();
        vehicleId = r.vehicleId();
        guestId = r.guestId();
        startsAt = r.startsAt();
        expiresAt = r.expiresAt();
        endsAt = r.endsAt();
        status = r.status();
        depositCents = r.depositCents();
        paymentAuthorizationId = r.paymentAuthorizationId();
        contractVersion = r.contractVersion();
        cancelledAt = r.cancelledAt();
    }

    Reservation toDomain() {
        return new Reservation(id, vehicleId, guestId, startsAt, expiresAt, endsAt, status, depositCents,
                paymentAuthorizationId, contractVersion, cancelledAt);
    }
}
