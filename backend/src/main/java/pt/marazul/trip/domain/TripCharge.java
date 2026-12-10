package pt.marazul.trip.domain;

public record TripCharge(long chargedMinutes, long unlockFeeCents, long timeCents, long surchargeMinutes,
                         long surchargeCents) {
    public TripCharge {
        if (chargedMinutes < 0 || unlockFeeCents < 0 || timeCents < 0 || surchargeMinutes < 0 || surchargeCents < 0) {
            throw new IllegalArgumentException("Os valores do encargo não podem ser negativos.");
        }
    }

    public long totalCents() {
        return Math.addExact(Math.addExact(unlockFeeCents, timeCents), surchargeCents);
    }
}
