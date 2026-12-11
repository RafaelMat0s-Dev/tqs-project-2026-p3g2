package pt.marazul.maintenance.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.net.URI;
import java.security.Principal;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pt.marazul.maintenance.application.TicketNotFound;
import pt.marazul.maintenance.application.TicketService;
import pt.marazul.maintenance.application.TicketVehicleNotFound;
import pt.marazul.maintenance.domain.Severity;
import pt.marazul.maintenance.domain.Ticket;

@RestController
@RequestMapping("/api/tickets")
@Tag(name = "Bilhetes de manutenção", description = "Ciclo do bilhete de manutenção: abrir (retira a bicicleta de serviço), atribuir a um técnico e fechar no terreno (US-E10-01, US-E10-02, US-E10-03). O prazo vem do contrato (BR15) e conta-se em horas de operação.")
@SecurityRequirement(name = "staffSession")
public class TicketController {
    private final TicketService tickets;

    public TicketController(TicketService tickets) {
        this.tickets = tickets;
    }

    @Operation(summary = "Abrir um bilhete de manutenção",
            description = "Cria o bilhete e põe a bicicleta em `MAINTENANCE`, cancelando as reservas futuras dela. O prazo calcula-se pela gravidade com os prazos do contrato (BR15): CRITICAL, NORMAL ou PLANNED. Só um bilhete aberto por bicicleta.")
    @ApiResponse(responseCode = "201", description = "Bilhete aberto")
    @ApiResponse(responseCode = "400", description = "Pedido inválido: corpo mal formado ou campo obrigatório em falta (Problem Details com os campos em erro)")
    @ApiResponse(responseCode = "401", description = "Sem sessão da equipa: faça login em POST /api/auth/login")
    @ApiResponse(responseCode = "403", description = "Só coordenadores podem abrir bilhetes, ou falta o cabeçalho CSRF")
    @ApiResponse(responseCode = "404", description = "Bicicleta não encontrada")
    @ApiResponse(responseCode = "409", description = "Já existe um bilhete aberto (TICKET_ALREADY_OPEN)")
    @ApiResponse(responseCode = "422", description = "Bicicleta abatida ou transição inválida (VEHICLE_LIFECYCLE)")
    @PostMapping
    @PreAuthorize("hasRole('COORDINATOR')")
    public ResponseEntity<TicketView> open(@Valid @RequestBody OpenTicketRequest request) {
        Ticket ticket = tickets.open(request.vehicleCode(), request.severity(), request.description());
        return ResponseEntity.created(URI.create("/api/tickets/" + ticket.id())).body(TicketView.of(ticket, false));
    }

    @Operation(summary = "Listar os bilhetes abertos",
            description = "Devolve os bilhetes abertos por prazo, do que vence primeiro para o que vence depois, com `overdue` a indicar o atraso.")
    @ApiResponse(responseCode = "200", description = "Bilhetes abertos")
    @ApiResponse(responseCode = "401", description = "Sem sessão da equipa: faça login em POST /api/auth/login")
    @ApiResponse(responseCode = "403", description = "Só coordenadores podem listar todos os bilhetes")
    @GetMapping
    @PreAuthorize("hasRole('COORDINATOR')")
    public List<TicketView> list() {
        return tickets.listOpen().stream().map(TicketView::of).toList();
    }

    @PutMapping("/{id}/assignee")
    @Operation(summary = "Atribuir um bilhete a um técnico",
            description = "Substitui a atribuição anterior, se houver. Só técnicos ativos podem receber bilhetes.",
            parameters = {@Parameter(name = "id", in = ParameterIn.PATH, description = "Identificador do bilhete", example = "4a8e1c37-9b52-4f06-83d1-7c0b2e5a6d19")})
    @ApiResponse(responseCode = "200", description = "Bilhete atribuído")
    @ApiResponse(responseCode = "400", description = "Pedido inválido: corpo mal formado ou campo obrigatório em falta (Problem Details com os campos em erro)")
    @ApiResponse(responseCode = "401", description = "Sem sessão da equipa: faça login em POST /api/auth/login")
    @ApiResponse(responseCode = "403", description = "Só coordenadores podem atribuir bilhetes, ou falta o cabeçalho CSRF")
    @ApiResponse(responseCode = "404", description = "Bilhete não encontrado ou já fechado")
    @ApiResponse(responseCode = "422", description = "O destinatário não é um técnico ativo (ASSIGNEE_NOT_TECHNICIAN)")
    @PreAuthorize("hasRole('COORDINATOR')")
    public TicketView assign(@PathVariable UUID id, @Valid @RequestBody AssignRequest request) {
        return TicketView.of(tickets.assign(id, request.technicianId()));
    }

    @PostMapping("/{id}/close")
    @Operation(summary = "Fechar um bilhete atribuído a mim",
            description = "Só o técnico a quem o bilhete está atribuído o fecha, com a descrição do trabalho feito. A bicicleta volta a `AVAILABLE` e o bilhete conta como fechado no prazo ou fora dele (`closedOnTime`), que alimenta o indicador da gestora.",
            parameters = {@Parameter(name = "id", in = ParameterIn.PATH, description = "Identificador do bilhete", example = "4a8e1c37-9b52-4f06-83d1-7c0b2e5a6d19")})
    @ApiResponse(responseCode = "200", description = "Bilhete fechado")
    @ApiResponse(responseCode = "400", description = "Descrição do trabalho feito em falta ou com mais de 500 caracteres")
    @ApiResponse(responseCode = "401", description = "Sem sessão da equipa: faça login em POST /api/auth/login")
    @ApiResponse(responseCode = "403", description = "Só técnicos podem fechar bilhetes, ou falta o cabeçalho CSRF")
    @ApiResponse(responseCode = "404", description = "Bilhete não encontrado, fechado ou atribuído a outro técnico")
    @ApiResponse(responseCode = "409", description = "A bicicleta mudou de estado entretanto (VEHICLE_STATE_CHANGED); tente de novo")
    @PreAuthorize("hasRole('TECHNICIAN')")
    public TicketView close(@PathVariable UUID id, @Valid @RequestBody CloseTicketRequest request,
            Principal principal) {
        return TicketView.of(tickets.close(id, principal.getName(), request.resolution()), false);
    }

    @GetMapping("/technicians")
    @Operation(summary = "Listar os técnicos ativos",
            description = "É a lista a que se pode atribuir bilhetes; contas desativadas não aparecem.")
    @ApiResponse(responseCode = "200", description = "Técnicos ativos")
    @ApiResponse(responseCode = "401", description = "Sem sessão da equipa: faça login em POST /api/auth/login")
    @ApiResponse(responseCode = "403", description = "Só coordenadores")
    @PreAuthorize("hasRole('COORDINATOR')")
    public List<TechnicianView> technicians() {
        return tickets.technicians().stream().map(t -> new TechnicianView(t.id(), t.name())).toList();
    }

    @GetMapping("/mine")
    @Operation(summary = "Listar os meus bilhetes abertos",
            description = "Os bilhetes abertos atribuídos ao técnico autenticado, por prazo. É a lista de trabalho do técnico no terreno.")
    @ApiResponse(responseCode = "200", description = "Bilhetes do técnico")
    @ApiResponse(responseCode = "401", description = "Sem sessão da equipa: faça login em POST /api/auth/login")
    @ApiResponse(responseCode = "403", description = "Só técnicos")
    @PreAuthorize("hasRole('TECHNICIAN')")
    public List<TicketView> mine(Principal principal) {
        return tickets.listMine(principal.getName()).stream().map(TicketView::of).toList();
    }

    @ExceptionHandler(TicketNotFound.class)
    ProblemDetail ticketNotFound(TicketNotFound exception, HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, exception.getMessage());
        problem.setTitle("Bilhete não encontrado");
        problem.setInstance(URI.create(request.getRequestURI()));
        return problem;
    }

    @ExceptionHandler(TicketVehicleNotFound.class)
    ProblemDetail notFound(TicketVehicleNotFound exception, HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, exception.getMessage());
        problem.setTitle("Bicicleta não encontrada");
        problem.setInstance(URI.create(request.getRequestURI()));
        return problem;
    }

    @Schema(description = "Pedido para abrir um bilhete")
    public record OpenTicketRequest(@Schema(description = "Código da bicicleta (B-NN ou B-NNN)") @NotNull @Pattern(regexp = "B-\\d{2,3}") String vehicleCode,
            @Schema(description = "Gravidade: CRITICAL, NORMAL ou PLANNED; decide o prazo do contrato (BR15)") @NotNull Severity severity, @Schema(description = "O que está avariado (máximo 500 caracteres)") @NotBlank @Size(max = 500) String description) { }

    @Schema(description = "Pedido para atribuir um bilhete")
    public record AssignRequest(@Schema(description = "Identificador do técnico (campo `id` de GET /api/tickets/technicians)") @NotNull UUID technicianId) { }

    @Schema(description = "Técnico ativo")
    public record TechnicianView(@Schema(description = "Identificador do técnico") UUID id, @Schema(description = "Nome do técnico") String name) { }
}
