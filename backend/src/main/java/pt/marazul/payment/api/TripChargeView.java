package pt.marazul.payment.api;

import io.swagger.v3.oas.annotations.media.Schema;
import pt.marazul.payment.domain.GuestCharge;
import pt.marazul.payment.domain.SettlementPolicy;

import java.time.Instant;
import java.util.UUID;

@Schema(description = "Encargo de uma viagem")
public record TripChargeView(@Schema(description = "Viagem a que o encargo pertence") UUID tripId, @Schema(description = "Instante em que o encargo foi criado (UTC)") Instant createdAt, @Schema(description = "Instante em que ficou liquidado (UTC); `null` enquanto não") Instant settledAt, @Schema(description = "Encargo total, em cêntimos") long chargeCents, @Schema(description = "Caução pré-autorizada, em cêntimos") long depositCents,
                             @Schema(description = "Parte da caução capturada") long capturedCents, @Schema(description = "Parte da caução libertada") long releasedCents, @Schema(description = "Diferença cobrada à parte") long extraCents, @Schema(description = "SETTLING, CAPTURED, CHARGED, PENDING ou FAILED") Status status, @Schema(description = "Parte ainda por cobrar, em cêntimos") long pendingCents,
                             @Schema(description = "Tentativas de cobrança feitas") int attempts, @Schema(description = "`true` se o serviço vai tentar de novo") boolean retrying) {
    public enum Status { SETTLING, CAPTURED, CHARGED, PENDING, FAILED }

    static TripChargeView from(GuestCharge charge, SettlementPolicy policy) {
        var settlement = charge.settlement();
        return new TripChargeView(charge.tripId(), charge.createdAt(), charge.settledAt(), settlement.chargeCents(),
                settlement.depositCents(), settlement.capturedCents(), settlement.releasedCents(),
                settlement.extraCents(), Status.valueOf(charge.status().name()), charge.pendingCents(),
                charge.attempts(), charge.retrying(policy));
    }
}
