package pt.marazul.maintenance.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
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
public class TicketController {
    private final TicketService tickets;

    public TicketController(TicketService tickets) {
        this.tickets = tickets;
    }

    @PostMapping
    @PreAuthorize("hasRole('COORDINATOR')")
    @Operation(summary = "Abrir bilhete de manutenção (retira a bicicleta de serviço)")
    @ApiResponse(responseCode = "201", description = "Bilhete aberto")
    @ApiResponse(responseCode = "400", description = "Pedido inválido")
    @ApiResponse(responseCode = "403", description = "Só coordenadores podem abrir bilhetes")
    @ApiResponse(responseCode = "404", description = "Bicicleta não encontrada")
    @ApiResponse(responseCode = "409", description = "Já existe um bilhete aberto (TICKET_ALREADY_OPEN)")
    @ApiResponse(responseCode = "422", description = "Bicicleta abatida ou transição inválida (VEHICLE_LIFECYCLE)")
    public ResponseEntity<TicketView> open(@Valid @RequestBody OpenTicketRequest request) {
        Ticket ticket = tickets.open(request.vehicleCode(), request.severity(), request.description());
        return ResponseEntity.created(URI.create("/api/tickets/" + ticket.id())).body(TicketView.of(ticket, false));
    }

    @GetMapping
    @PreAuthorize("hasRole('COORDINATOR')")
    @Operation(summary = "Listar bilhetes abertos por prazo, com indicação de atraso")
    @ApiResponse(responseCode = "200", description = "Bilhetes abertos")
    @ApiResponse(responseCode = "403", description = "Só coordenadores podem listar todos os bilhetes")
    public List<TicketView> list() {
        return tickets.listOpen().stream().map(TicketView::of).toList();
    }

    @PutMapping("/{id}/assignee")
    @PreAuthorize("hasRole('COORDINATOR')")
    @Operation(summary = "Atribuir um bilhete aberto a um técnico (substitui a atribuição anterior)")
    @ApiResponse(responseCode = "200", description = "Bilhete atribuído")
    @ApiResponse(responseCode = "400", description = "Pedido inválido")
    @ApiResponse(responseCode = "403", description = "Só coordenadores podem atribuir bilhetes")
    @ApiResponse(responseCode = "404", description = "Bilhete não encontrado ou fechado")
    @ApiResponse(responseCode = "422", description = "Só técnicos ativos (ASSIGNEE_NOT_TECHNICIAN)")
    public TicketView assign(@PathVariable UUID id, @Valid @RequestBody AssignRequest request) {
        return TicketView.of(tickets.assign(id, request.technicianId()));
    }

    @PostMapping("/{id}/close")
    @PreAuthorize("hasRole('TECHNICIAN')")
    @Operation(summary = "Fechar um bilhete atribuído ao técnico autenticado (a bicicleta volta a ficar disponível)")
    @ApiResponse(responseCode = "200", description = "Bilhete fechado")
    @ApiResponse(responseCode = "400", description = "Descrição do trabalho feito em falta ou com mais de 500 caracteres")
    @ApiResponse(responseCode = "403", description = "Só técnicos podem fechar bilhetes")
    @ApiResponse(responseCode = "404", description = "Bilhete não encontrado, fechado ou atribuído a outro técnico")
    @ApiResponse(responseCode = "409", description = "A bicicleta mudou de estado entretanto (VEHICLE_STATE_CHANGED); tente de novo")
    public TicketView close(@PathVariable UUID id, @Valid @RequestBody CloseTicketRequest request,
            Principal principal) {
        return TicketView.of(tickets.close(id, principal.getName(), request.resolution()), false);
    }

    @GetMapping("/technicians")
    @PreAuthorize("hasRole('COORDINATOR')")
    @Operation(summary = "Listar os técnicos ativos, a quem se pode atribuir bilhetes")
    @ApiResponse(responseCode = "200", description = "Técnicos ativos")
    @ApiResponse(responseCode = "403", description = "Só coordenadores")
    public List<TechnicianView> technicians() {
        return tickets.technicians().stream().map(t -> new TechnicianView(t.id(), t.name())).toList();
    }

    @GetMapping("/mine")
    @PreAuthorize("hasRole('TECHNICIAN')")
    @Operation(summary = "Listar os bilhetes abertos atribuídos ao técnico autenticado, por prazo")
    @ApiResponse(responseCode = "200", description = "Bilhetes do técnico")
    @ApiResponse(responseCode = "403", description = "Só técnicos")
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

    public record OpenTicketRequest(@NotNull @Pattern(regexp = "B-\\d{2,3}") String vehicleCode,
            @NotNull Severity severity, @NotBlank @Size(max = 500) String description) { }

    public record AssignRequest(@NotNull UUID technicianId) { }

    public record TechnicianView(UUID id, String name) { }
}
