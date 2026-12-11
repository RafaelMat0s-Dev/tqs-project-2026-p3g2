package pt.marazul.maintenance.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CloseTicketRequest(@NotBlank @Size(max = 500) String resolution) { }
