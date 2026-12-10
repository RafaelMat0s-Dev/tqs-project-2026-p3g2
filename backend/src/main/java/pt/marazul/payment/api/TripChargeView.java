package pt.marazul.payment.api;

import pt.marazul.payment.domain.GuestCharge;

import java.time.Instant;
import java.util.UUID;

public record TripChargeView(UUID tripId, Instant settledAt, long chargeCents, long depositCents, long capturedCents,
                             long releasedCents, long extraCents, Status status, long pendingCents) {
    public enum Status { CAPTURED, CHARGED, PENDING }

    static TripChargeView from(GuestCharge charge) {
        var settlement = charge.settlement();
        return new TripChargeView(charge.tripId(), charge.settledAt(), settlement.chargeCents(),
                settlement.depositCents(), settlement.capturedCents(), settlement.releasedCents(),
                settlement.extraCents(), Status.valueOf(charge.status().name()), charge.pendingCents());
    }
}
