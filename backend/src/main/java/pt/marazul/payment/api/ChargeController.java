package pt.marazul.payment.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

@RestController
@RequestMapping("/api/charges")
@Tag(name = "Encargos do hóspede", description = "Histórico dos encargos das viagens do hóspede autenticado e do valor ainda por cobrar. Só leitura. Todos os valores são inteiros em cêntimos.")
@SecurityRequirement(name = "guestBearer")
public class ChargeController {
    private static final String ACCESS_DENIED_TYPE = "urn:marazul:erro:acesso-negado";

    private final PaymentFacade payments;

    public ChargeController(PaymentFacade payments) {
        this.payments = payments;
    }

    @GetMapping
    @Operation(summary = "Listar os encargos das viagens do hóspede",
            description = "Devolve um encargo por viagem terminada e o total ainda pendente (`pendingCents`). Cada encargo mostra como foi liquidado: quanto da caução foi capturado, quanto foi libertado e quanto foi cobrado à parte (regras BR9, BR10 e BR11). Um encargo `PENDING` ou `FAILED` é tentado de novo pelo serviço; o hóspede não tem de fazer nada. O identificador do hóspede vem do token; o parâmetro `guestId` é opcional e, se vier, tem de ser o do próprio hóspede.",
            parameters = {@Parameter(name = "guestId", in = ParameterIn.QUERY, description = "Identificador do hóspede; opcional, só aceita o do próprio", example = "2e9b4c71-5a03-4d8e-b6f2-8c1a7d0e3b54")})
    @ApiResponse(responseCode = "200", description = "Encargos do hóspede (lista vazia se ainda não terminou nenhuma viagem)")
    @ApiResponse(responseCode = "401", description = "Sem sessão de hóspede válida: faça login em POST /api/auth/guest e envie o token em Authorization: Bearer")
    @ApiResponse(responseCode = "403", description = "A sessão não é de hóspede, ou `guestId` é de outro hóspede")
    public GuestChargesView mine(@RequestParam(name = "guestId", required = false) String guestId,
                                 Authentication authentication) {
        String authenticated = authentication.getName();
        if (guestId != null && !guestId.isBlank() && !guestId.equals(authenticated)) {
            throw new NotTheGuestsCharges();
        }
        return payments.chargesOf(authenticated);
    }

    @GetMapping("/{guestId}")
    @Operation(summary = "Listar os encargos de um hóspede pelo identificador",
            description = "Igual a `GET /api/charges`, com o identificador do hóspede no caminho. Só aceita o identificador do próprio hóspede autenticado; o de outro hóspede dá 403.",
            parameters = {@Parameter(name = "guestId", in = ParameterIn.PATH, description = "Identificador do hóspede; tem de ser o do token", example = "2e9b4c71-5a03-4d8e-b6f2-8c1a7d0e3b54")})
    @ApiResponse(responseCode = "200", description = "Encargos do hóspede (lista vazia se ainda não terminou nenhuma viagem)")
    @ApiResponse(responseCode = "401", description = "Sem sessão de hóspede válida: faça login em POST /api/auth/guest e envie o token em Authorization: Bearer")
    @ApiResponse(responseCode = "403", description = "A sessão não é de hóspede, ou o identificador é de outro hóspede")
    public GuestChargesView ofGuest(@PathVariable String guestId, Authentication authentication) {
        String authenticated = authentication.getName();
        if (!guestId.equals(authenticated)) {
            throw new NotTheGuestsCharges();
        }
        return payments.chargesOf(authenticated);
    }

    @ExceptionHandler(NotTheGuestsCharges.class)
    ProblemDetail forbidden(NotTheGuestsCharges exception, HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, exception.getMessage());
        problem.setType(URI.create(ACCESS_DENIED_TYPE));
        problem.setTitle("Acesso negado");
        problem.setInstance(URI.create(request.getRequestURI()));
        return problem;
    }

    private static class NotTheGuestsCharges extends RuntimeException {
        NotTheGuestsCharges() {
            super("Não tem permissão para consultar os encargos de outro hóspede.");
        }
    }
}
