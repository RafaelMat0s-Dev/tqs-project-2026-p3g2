package pt.marazul.maintenance.api;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;
import pt.marazul.maintenance.application.ListedTicket;
import pt.marazul.maintenance.domain.Severity;
import pt.marazul.maintenance.domain.Technician;
import pt.marazul.maintenance.domain.Ticket;
import pt.marazul.maintenance.domain.TicketState;

@Schema(description = "Bilhete de manutenção")
public record TicketView(@Schema(description = "Identificador do bilhete") UUID id, @Schema(description = "Bicicleta a que o bilhete pertence") String vehicleCode, @Schema(description = "CRITICAL, NORMAL ou PLANNED") Severity severity, @Schema(description = "Avaria descrita na abertura") String description, @Schema(description = "Instante de abertura (UTC)") Instant openedAt,
        @Schema(description = "Prazo de reparação (UTC), pela gravidade e pelo contrato (BR15)") Instant deadline, @Schema(description = "OPEN ou CLOSED") TicketState state, @Schema(description = "`true` se o prazo já passou e o bilhete continua aberto") boolean overdue, @Schema(description = "Técnico atribuído; `null` se ainda não foi atribuído") AssigneeView assignee,
        @Schema(description = "Instante do fecho (UTC); `null` se está aberto") Instant closedAt, @Schema(description = "Trabalho feito, escrito pelo técnico ao fechar; `null` se está aberto") String resolution, @Schema(description = "`true` se fechou até ao prazo; `null` enquanto aberto") Boolean closedOnTime) {

    static TicketView of(Ticket ticket, boolean overdue) {
        return new TicketView(ticket.id(), ticket.vehicleCode(), ticket.severity(), ticket.description(),
                ticket.openedAt(), ticket.deadline(), ticket.state(), overdue,
                ticket.assignee() == null ? null : AssigneeView.of(ticket.assignee()),
                ticket.closedAt(), ticket.resolution(),
                ticket.state() == TicketState.CLOSED ? ticket.onTime() : null);
    }

    static TicketView of(ListedTicket listed) {
        return of(listed.ticket(), listed.overdue());
    }

    public record AssigneeView(@Schema(description = "Identificador do técnico") UUID id, @Schema(description = "Nome do técnico") String name) {
        static AssigneeView of(Technician technician) {
            return new AssigneeView(technician.id(), technician.name());
        }
    }
}
