package pt.marazul.payment.api;

import pt.marazul.payment.domain.GuestCharge;
import pt.marazul.payment.domain.SettlementPolicy;

import java.time.Instant;
import java.util.UUID;

public record TripChargeView(UUID tripId, Instant createdAt, Instant settledAt, long chargeCents, long depositCents,
                             long capturedCents, long releasedCents, long extraCents, Status status, long pendingCents,
                             int attempts, boolean retrying) {
    public enum Status { SETTLING, CAPTURED, CHARGED, PENDING, FAILED }

    static TripChargeView from(GuestCharge charge, SettlementPolicy policy) {
        var settlement = charge.settlement();
        return new TripChargeView(charge.tripId(), charge.createdAt(), charge.settledAt(), settlement.chargeCents(),
                settlement.depositCents(), settlement.capturedCents(), settlement.releasedCents(),
                settlement.extraCents(), Status.valueOf(charge.status().name()), charge.pendingCents(),
                charge.attempts(), charge.retrying(policy));
    }
}
