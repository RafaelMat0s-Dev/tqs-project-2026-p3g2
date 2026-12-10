package pt.marazul.trip.domain;

public record TripCharge(long chargedMinutes, long unlockFeeCents, long timeCents) {
    public TripCharge {
        if (chargedMinutes < 0 || unlockFeeCents < 0 || timeCents < 0) {
            throw new IllegalArgumentException("Os valores do encargo não podem ser negativos.");
        }
    }

    public long totalCents() {
        return Math.addExact(unlockFeeCents, timeCents);
    }
}
