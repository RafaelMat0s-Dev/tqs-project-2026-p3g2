package pt.marazul.payment.domain;

import java.time.Duration;

public record SettlementPolicy(int maxAttempts, Duration retryDelay) {
    public SettlementPolicy {
        if (maxAttempts < 1) {
            throw new IllegalArgumentException("A liquidação tem de ter pelo menos uma tentativa.");
        }
        if (retryDelay == null || retryDelay.isNegative()) {
            throw new IllegalArgumentException("O atraso entre tentativas não pode ser negativo.");
        }
    }
}
