package pt.marazul.booking.infrastructure;

import org.springframework.stereotype.Component;
import pt.marazul.booking.application.GuestEligibilityPort;
import pt.marazul.booking.domain.ReservationRuleViolation;
import pt.marazul.identity.api.GuestFacade;

import java.time.Instant;
import java.util.UUID;

@Component
public class IdentityGuestEligibilityAdapter implements GuestEligibilityPort {
    private final GuestFacade guests;

    public IdentityGuestEligibilityAdapter(GuestFacade guests) {
        this.guests = guests;
    }

    @Override
    public void assertCanReserve(String guestId, Instant at) {
        UUID id;
        try {
            id = UUID.fromString(guestId);
        } catch (IllegalArgumentException invalid) {
            throw new ReservationRuleViolation("BR14", "O hóspede não está identificado.");
        }
        guests.assertCanReserve(id, at);
    }
}
