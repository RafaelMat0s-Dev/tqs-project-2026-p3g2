package pt.marazul.payment.domain;

import pt.marazul.shared.domain.BusinessRuleViolation;

public record DepositSettlement(long chargeCents, long depositCents, long capturedCents, long releasedCents,
                                long extraCents) {
    public static final String RULE = "BR9";

    public static DepositSettlement of(long chargeCents, long depositCents) {
        if (chargeCents < 0) {
            throw new BusinessRuleViolation(RULE, "O encargo da viagem não pode ser negativo.");
        }
        if (depositCents < 0) {
            throw new BusinessRuleViolation(RULE, "A caução não pode ser negativa.");
        }
        long captured = Math.min(chargeCents, depositCents);
        return new DepositSettlement(chargeCents, depositCents, captured, depositCents - captured, chargeCents - captured);
    }
}
