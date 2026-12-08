package pt.marazul.booking.application;

import java.time.Instant;

public interface GuestEligibilityPort {
    /** Propaga a BusinessRuleViolation (BR13/BR14) da identidade. */
    void assertCanReserve(String guestId, Instant at);
}
