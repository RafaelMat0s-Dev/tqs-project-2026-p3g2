package pt.marazul.payment.domain;

import java.time.Instant;
import java.util.UUID;

public record GuestCharge(UUID tripId, String guestId, String authorizationId, DepositSettlement settlement,
                          ChargeStatus status, int attempts, String lastError, Instant createdAt,
                          Instant nextAttemptAt, Instant settledAt) {
    private static final int MAX_ERROR_LENGTH = 500;

    public GuestCharge {
        if (tripId == null || guestId == null || guestId.isBlank() || settlement == null || status == null
                || createdAt == null || nextAttemptAt == null || attempts < 0) {
            throw new IllegalArgumentException("O encargo tem de indicar a viagem, o hóspede, os valores e as datas.");
        }
        if (status.isFinal() != (settledAt != null)) {
            throw new IllegalArgumentException("Só um encargo liquidado tem data de liquidação.");
        }
    }

    public static GuestCharge open(UUID tripId, String guestId, String authorizationId, DepositSettlement settlement,
                                   Instant now, SettlementPolicy policy) {
        return new GuestCharge(tripId, guestId, authorizationId, settlement, ChargeStatus.SETTLING, 0, null, now,
                now.plus(policy.retryDelay()), null);
    }

    public GuestCharge settled(boolean extraCharged, Instant now) {
        ChargeStatus result;
        if (settlement.extraCents() == 0) {
            result = ChargeStatus.CAPTURED;
        } else {
            result = extraCharged ? ChargeStatus.CHARGED : ChargeStatus.PENDING;
        }
        return new GuestCharge(tripId, guestId, authorizationId, settlement, result, attempts + 1, lastError,
                createdAt, now, now);
    }

    public GuestCharge failed(String error, Instant now, SettlementPolicy policy) {
        String message = error == null ? "erro desconhecido" : error;
        if (message.length() > MAX_ERROR_LENGTH) {
            message = message.substring(0, MAX_ERROR_LENGTH);
        }
        return new GuestCharge(tripId, guestId, authorizationId, settlement, ChargeStatus.FAILED, attempts + 1,
                message, createdAt, now.plus(policy.retryDelay()), null);
    }

    public boolean retrying(SettlementPolicy policy) {
        return !status.isFinal() && attempts < policy.maxAttempts();
    }

    public boolean dueForRetry(Instant now, SettlementPolicy policy) {
        return retrying(policy) && !nextAttemptAt.isAfter(now);
    }

    public boolean isPending() {
        return status == ChargeStatus.PENDING;
    }

    public long pendingCents() {
        return isPending() ? settlement.extraCents() : 0;
    }
}
