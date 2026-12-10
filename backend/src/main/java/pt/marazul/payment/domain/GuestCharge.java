package pt.marazul.payment.domain;

import java.time.Instant;
import java.util.UUID;

public record GuestCharge(UUID tripId, String guestId, DepositSettlement settlement, ChargeStatus status,
                          Instant settledAt) {
    public GuestCharge {
        if (tripId == null || guestId == null || guestId.isBlank() || settlement == null || status == null
                || settledAt == null) {
            throw new IllegalArgumentException("O encargo tem de indicar a viagem, o hóspede, os valores e a data.");
        }
    }

    public static GuestCharge settled(UUID tripId, String guestId, DepositSettlement settlement, boolean extraCharged,
                                      Instant settledAt) {
        ChargeStatus status;
        if (settlement.extraCents() == 0) {
            status = ChargeStatus.CAPTURED;
        } else {
            status = extraCharged ? ChargeStatus.CHARGED : ChargeStatus.PENDING;
        }
        return new GuestCharge(tripId, guestId, settlement, status, settledAt);
    }

    public long pendingCents() {
        return status == ChargeStatus.PENDING ? settlement.extraCents() : 0;
    }
}
