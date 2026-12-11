package pt.marazul.payment.api;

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
public class ChargeController {
    private static final String ACCESS_DENIED_TYPE = "urn:marazul:erro:acesso-negado";

    private final PaymentFacade payments;

    public ChargeController(PaymentFacade payments) {
        this.payments = payments;
    }

    @GetMapping
    public GuestChargesView mine(@RequestParam(name = "guestId", required = false) String guestId,
                                 Authentication authentication) {
        String authenticated = authentication.getName();
        if (guestId != null && !guestId.isBlank() && !guestId.equals(authenticated)) {
            throw new NotTheGuestsCharges();
        }
        return payments.chargesOf(authenticated);
    }

    @GetMapping("/{guestId}")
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
