package pt.marazul.payment.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/charges")
@Tag(name = "Encargos do hóspede", description = "Histórico dos encargos das viagens do hóspede autenticado e do valor ainda por cobrar. Só leitura. Todos os valores são inteiros em cêntimos.")
@SecurityRequirement(name = "guestBearer")
public class ChargeController {
    private final PaymentFacade payments;

    public ChargeController(PaymentFacade payments) {
        this.payments = payments;
    }

    @GetMapping
    @Operation(summary = "Listar os encargos das viagens do hóspede",
            description = "Devolve um encargo por viagem terminada e o total ainda pendente (`pendingCents`). Cada encargo mostra como foi liquidado: quanto da caução foi capturado, quanto foi libertado e quanto foi cobrado à parte (regras BR9, BR10 e BR11). Um encargo `PENDING` ou `FAILED` é tentado de novo pelo serviço; o hóspede não tem de fazer nada. O identificador do hóspede vem do token, nunca do pedido.")
    @ApiResponse(responseCode = "200", description = "Encargos do hóspede (lista vazia se ainda não terminou nenhuma viagem)")
    @ApiResponse(responseCode = "401", description = "Sem sessão de hóspede válida: faça login em POST /api/auth/guest e envie o token em Authorization: Bearer")
    @ApiResponse(responseCode = "403", description = "A sessão não é de hóspede")
    public GuestChargesView mine(Authentication authentication) {
        return payments.chargesOf(authentication.getName());
    }
}
