package pt.marazul.payment.api;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/charges")
public class ChargeController {
    private final PaymentFacade payments;

    public ChargeController(PaymentFacade payments) {
        this.payments = payments;
    }

    @GetMapping
    public GuestChargesView mine(Authentication authentication) {
        return payments.chargesOf(authentication.getName());
    }
}
