package pt.marazul.booking.infrastructure;

import org.springframework.stereotype.Component;
import pt.marazul.booking.application.GuestEligibilityPort;

import java.time.Instant;

// provisório: substituído na Task 5 (ainda não liga à identity; não valida BR13/BR14)
@Component
public class IdentityGuestEligibilityAdapter implements GuestEligibilityPort {
    @Override
    public void assertCanReserve(String guestId, Instant at) {
    }
}
