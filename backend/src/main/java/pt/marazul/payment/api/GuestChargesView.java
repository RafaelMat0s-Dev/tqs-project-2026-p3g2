package pt.marazul.payment.api;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "Encargos do hóspede")
public record GuestChargesView(@Schema(description = "Encargos por viagem") List<TripChargeView> charges, @Schema(description = "Total ainda por cobrar, em cêntimos") long pendingCents) {
}
