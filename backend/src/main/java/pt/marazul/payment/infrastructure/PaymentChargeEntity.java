package pt.marazul.payment.infrastructure;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import pt.marazul.payment.domain.ChargeStatus;
import pt.marazul.payment.domain.DepositSettlement;
import pt.marazul.payment.domain.GuestCharge;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "payment_charge")
public class PaymentChargeEntity {
    @Id
    @Column(name = "trip_id")
    private UUID tripId;

    @Column(name = "guest_id", nullable = false, updatable = false)
    private String guestId;

    @Column(name = "authorization_id", updatable = false)
    private String authorizationId;

    @Column(name = "charge_cents", nullable = false, updatable = false)
    private long chargeCents;

    @Column(name = "deposit_cents", nullable = false, updatable = false)
    private long depositCents;

    @Column(name = "captured_cents", nullable = false, updatable = false)
    private long capturedCents;

    @Column(name = "released_cents", nullable = false, updatable = false)
    private long releasedCents;

    @Column(name = "extra_cents", nullable = false, updatable = false)
    private long extraCents;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private ChargeStatus status;

    @Column(name = "attempts", nullable = false)
    private int attempts;

    @Column(name = "last_error")
    private String lastError;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "next_attempt_at", nullable = false)
    private Instant nextAttemptAt;

    @Column(name = "settled_at")
    private Instant settledAt;

    protected PaymentChargeEntity() { }

    PaymentChargeEntity(GuestCharge charge) {
        DepositSettlement settlement = charge.settlement();
        tripId = charge.tripId();
        guestId = charge.guestId();
        authorizationId = charge.authorizationId();
        chargeCents = settlement.chargeCents();
        depositCents = settlement.depositCents();
        capturedCents = settlement.capturedCents();
        releasedCents = settlement.releasedCents();
        extraCents = settlement.extraCents();
        status = charge.status();
        attempts = charge.attempts();
        lastError = charge.lastError();
        createdAt = charge.createdAt();
        nextAttemptAt = charge.nextAttemptAt();
        settledAt = charge.settledAt();
    }

    GuestCharge toDomain() {
        return new GuestCharge(tripId, guestId, authorizationId,
                new DepositSettlement(chargeCents, depositCents, capturedCents, releasedCents, extraCents), status,
                attempts, lastError, createdAt, nextAttemptAt, settledAt);
    }
}
