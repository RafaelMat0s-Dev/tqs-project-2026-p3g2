package pt.marazul.identity.api;

import org.springframework.stereotype.Component;
import pt.marazul.identity.application.GuestEligibility;

import java.time.Instant;
import java.util.UUID;

@Component
public class IdentityGuestFacade implements GuestFacade {
    private final GuestEligibility eligibility;

    public IdentityGuestFacade(GuestEligibility eligibility) {
        this.eligibility = eligibility;
    }

    @Override
    public void assertCanReserve(UUID guestId, Instant start) {
        eligibility.assertCanReserve(guestId, start);
    }
}
