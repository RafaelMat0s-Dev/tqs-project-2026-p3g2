package pt.marazul.maintenance.api;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Pedido para fechar um bilhete")
public record CloseTicketRequest(@Schema(description = "Descrição do trabalho feito (obrigatória, máximo 500 caracteres)") @NotBlank @Size(max = 500) String resolution) { }
