package pt.marazul.booking.infrastructure;

import org.springframework.stereotype.Component;
import pt.marazul.booking.application.GuestEligibilityPort;
import pt.marazul.identity.api.GuestFacade;

import java.time.Instant;

// provisório: substituído na Task 5 (ainda não liga à identity; não valida BR13/BR14)
@Component
public class IdentityGuestEligibilityAdapter implements GuestEligibilityPort {
    private final GuestFacade guests;

    public IdentityGuestEligibilityAdapter(GuestFacade guests) {
        this.guests = guests;
    }

    @Override
    public void assertCanReserve(String guestId, Instant at) {
    }
}
