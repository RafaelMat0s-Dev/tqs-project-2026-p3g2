package pt.marazul.booking.api;

import io.swagger.v3.oas.annotations.media.Schema;
import pt.marazul.booking.domain.Reservation;

import java.time.Instant;
import java.util.UUID;

@Schema(description = "Reserva do hóspede")
public record BookingResponse(@Schema(description = "Identificador da reserva; é o `reservationId` do desbloqueio") UUID id, @Schema(description = "Identificador da bicicleta") UUID vehicleId, @Schema(description = "Código da bicicleta (B-NN)") String vehicleCode, @Schema(description = "Hub onde a bicicleta está para levantar") String hubId, @Schema(description = "RESERVED, CONVERTED (em viagem), EXPIRED, CANCELLED ou COMPLETED") String status, @Schema(description = "Início da reserva (UTC)") Instant startsAt,
                              @Schema(description = "Fim da janela de levantamento (UTC): depois disto a reserva expira") Instant expiresAt, @Schema(description = "Fim previsto da reserva, com a duração máxima do contrato (UTC)") Instant endsAt, @Schema(description = "Caução pré-autorizada, em cêntimos") long depositCents, @Schema(description = "Instante do cancelamento (UTC); `null` se não foi cancelada") Instant cancelledAt) {
    static BookingResponse of(Reservation reservation, String vehicleCode, String hubId) {
        return new BookingResponse(reservation.id(), reservation.vehicleId(), vehicleCode, hubId, reservation.status().name(),
                reservation.startsAt(), reservation.expiresAt(), reservation.endsAt(), reservation.depositCents(),
                reservation.cancelledAt());
    }
}
