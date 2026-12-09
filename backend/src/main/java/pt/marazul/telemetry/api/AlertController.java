package pt.marazul.telemetry.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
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
import pt.marazul.telemetry.domain.AlertAlreadyAcknowledged;

@RestController
@RequestMapping("/api/alerts")
public class AlertController {
    private final AlertService alerts;

    public AlertController(AlertService alerts) {
        this.alerts = alerts;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('COORDINATOR','TECHNICIAN')")
    @Operation(summary = "Listar alertas de choque por confirmar")
    public List<AlertView> list() {
        return alerts.open().stream().map(AlertView::of).toList();
    }

    @PatchMapping("/{id}/ack")
    @PreAuthorize("hasRole('COORDINATOR')")
    @Operation(summary = "Confirmar alerta de choque")
    @ApiResponse(responseCode = "404", description = "Alerta não encontrado")
    @ApiResponse(responseCode = "409", description = "Alerta já confirmado")
    public AlertView acknowledge(@PathVariable UUID id, Authentication authentication) {
        return AlertView.of(alerts.acknowledge(id, authentication.getName()));
    }

    @ExceptionHandler(AlertNotFound.class)
    ProblemDetail notFound(AlertNotFound exception, HttpServletRequest request) {
        return problem(HttpStatus.NOT_FOUND, "Alerta não encontrado", exception.getMessage(), request);
    }

    @ExceptionHandler(AlertAlreadyAcknowledged.class)
    ProblemDetail alreadyAcknowledged(AlertAlreadyAcknowledged exception, HttpServletRequest request) {
        return problem(HttpStatus.CONFLICT, "Alerta já confirmado", exception.getMessage(), request);
    }

    private static ProblemDetail problem(HttpStatus status, String title, String detail,
            HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        problem.setInstance(URI.create(request.getRequestURI()));
        return problem;
    }
}
