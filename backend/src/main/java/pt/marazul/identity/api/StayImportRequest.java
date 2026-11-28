package pt.marazul.identity.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

public record StayImportRequest(
        @NotNull(message = "Campo obrigatório.") @Size(max = 500, message = "No máximo 500 estadias.") @Valid List<@NotNull(message = "Campo obrigatório.") @Valid StayRequest> stays) {

    public record StayRequest(
            @NotBlank(message = "Campo obrigatório.") @Size(max = 64, message = "No máximo 64 caracteres.") String externalRef,
            @NotNull(message = "Campo obrigatório.") OffsetDateTime checkIn,
            @NotNull(message = "Campo obrigatório.") OffsetDateTime checkOut,
            @NotNull(message = "Campo obrigatório.") @Size(max = 20, message = "No máximo 20 ocupantes por estadia.") @Valid List<@NotNull(message = "Campo obrigatório.") @Valid OccupantRequest> occupants) { }

    public record OccupantRequest(
            @NotBlank(message = "Campo obrigatório.") @Size(max = 64, message = "No máximo 64 caracteres.") String ref,
            @NotBlank(message = "Campo obrigatório.") @Size(max = 200, message = "No máximo 200 caracteres.") String name,
            @NotNull(message = "Campo obrigatório.") LocalDate birthDate,
            Boolean resetCode) { }
}
