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
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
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
    @ApiResponse(responseCode = "404", description = "Bicicleta não encontrada")
    @ApiResponse(responseCode = "409", description = "Já existe um bilhete aberto (TICKET_ALREADY_OPEN)")
    @ApiResponse(responseCode = "422", description = "Bicicleta abatida ou transição inválida (VEHICLE_LIFECYCLE)")
    public ResponseEntity<TicketView> open(@Valid @RequestBody OpenTicketRequest request) {
        Ticket ticket = tickets.open(request.vehicleCode(), request.severity(), request.description());
        return ResponseEntity.created(URI.create("/api/tickets/" + ticket.id())).body(TicketView.of(ticket, false));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('COORDINATOR','TECHNICIAN')")
    @Operation(summary = "Listar bilhetes abertos por prazo, com indicação de atraso")
    public List<TicketView> list() {
        return tickets.listOpen().stream().map(TicketView::of).toList();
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
}
