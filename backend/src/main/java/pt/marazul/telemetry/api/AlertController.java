package pt.marazul.telemetry.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pt.marazul.telemetry.application.AlertNotFound;
import pt.marazul.telemetry.application.AlertService;

@RestController
@RequestMapping("/api/alerts")
@Tag(name = "Alertas de choque", description = "Alertas gerados quando uma bicicleta assinala um choque (US-E5-02). Aparecem no painel da frota até alguém os confirmar.")
@SecurityRequirement(name = "staffSession")
public class AlertController {
    private final AlertService alerts;

    public AlertController(AlertService alerts) {
        this.alerts = alerts;
    }

    @GetMapping
    @Operation(summary = "Listar os alertas de choque por confirmar",
            description = "Devolve só os alertas ainda sem confirmação, do mais recente para o mais antigo. Quem confirma é a coordenação.")
    @ApiResponse(responseCode = "200", description = "Alertas por confirmar (pode ser lista vazia)")
    @ApiResponse(responseCode = "401", description = "Sem sessão da equipa: faça login em POST /api/auth/login")
    @ApiResponse(responseCode = "403", description = "Só coordenação e técnicos")
    @PreAuthorize("hasAnyRole('COORDINATOR','TECHNICIAN')")
    public List<AlertView> list() {
        return alerts.open().stream().map(AlertView::of).toList();
    }

    @PatchMapping("/{id}/ack")
    @Operation(summary = "Confirmar um alerta de choque",
            description = "Marca o alerta como visto pela conta autenticada e regista a hora. Confirmar duas vezes o mesmo alerta é um conflito (`rule` = `ALERT_ACK`).",
            parameters = {@Parameter(name = "id", in = ParameterIn.PATH, description = "Identificador do alerta", example = "3f2b8c1e-6a52-4d1c-9a43-0a6d2b7f9e10")})
    @ApiResponse(responseCode = "200", description = "Alerta confirmado")
    @ApiResponse(responseCode = "401", description = "Sem sessão da equipa: faça login em POST /api/auth/login")
    @ApiResponse(responseCode = "403", description = "Só a coordenação pode confirmar, ou falta o cabeçalho CSRF")
    @ApiResponse(responseCode = "404", description = "Alerta não encontrado")
    @ApiResponse(responseCode = "409", description = "Alerta já confirmado (ALERT_ACK)")
    @PreAuthorize("hasRole('COORDINATOR')")
    public AlertView acknowledge(@PathVariable UUID id, Authentication authentication) {
        return AlertView.of(alerts.acknowledge(id, authentication.getName()));
    }

    @ExceptionHandler(AlertNotFound.class)
    ProblemDetail notFound(AlertNotFound exception, HttpServletRequest request) {
        return problem(HttpStatus.NOT_FOUND, "Alerta não encontrado", exception.getMessage(), request);
    }

    private static ProblemDetail problem(HttpStatus status, String title, String detail,
            HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        problem.setInstance(URI.create(request.getRequestURI()));
        return problem;
    }
}
