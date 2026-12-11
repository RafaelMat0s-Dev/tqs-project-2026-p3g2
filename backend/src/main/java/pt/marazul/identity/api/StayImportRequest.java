package pt.marazul.identity.api;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

@Schema(description = "Pedido de importação de estadias")
public record StayImportRequest(
        @Schema(description = "Estadias a criar ou atualizar (máximo 500)") @NotNull(message = "Campo obrigatório.") @Size(max = 500, message = "No máximo 500 estadias.") @Valid List<@NotNull(message = "Campo obrigatório.") @Valid StayRequest> stays) {

    public record StayRequest(
            @Schema(description = "Referência da estadia no sistema do hotel; identifica a estadia nas atualizações (máximo 64 caracteres)") @NotBlank(message = "Campo obrigatório.") @Size(max = 64, message = "No máximo 64 caracteres.") String externalRef,
            @Schema(description = "Início da estadia, com fuso horário (ISO-8601)") @NotNull(message = "Campo obrigatório.") OffsetDateTime checkIn,
            @Schema(description = "Fim da estadia, com fuso horário (ISO-8601)") @NotNull(message = "Campo obrigatório.") OffsetDateTime checkOut,
            @Schema(description = "Ocupantes da estadia (máximo 20)") @NotNull(message = "Campo obrigatório.") @Size(max = 20, message = "No máximo 20 ocupantes por estadia.") @Valid List<@NotNull(message = "Campo obrigatório.") @Valid OccupantRequest> occupants) { }

    public record OccupantRequest(
            @Schema(description = "Referência do ocupante no sistema do hotel, única dentro da estadia (máximo 64 caracteres)") @NotBlank(message = "Campo obrigatório.") @Size(max = 64, message = "No máximo 64 caracteres.") String ref,
            @Schema(description = "Nome do ocupante (máximo 200 caracteres)") @NotBlank(message = "Campo obrigatório.") @Size(max = 200, message = "No máximo 200 caracteres.") String name,
            @Schema(description = "Data de nascimento; decide se é menor e se tem idade para ser autorizado (BR14)") @NotNull(message = "Campo obrigatório.") LocalDate birthDate,
            @Schema(description = "`true` para emitir um novo código pessoal a um ocupante que já existia; omitido ou `false` mantém o código") Boolean resetCode) { }
}
