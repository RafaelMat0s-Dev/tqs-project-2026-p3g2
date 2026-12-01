package pt.marazul.identity.api;

import java.time.Instant;
import java.util.UUID;

public interface GuestFacade {
    /** Throws a business rule violation (BR13/BR14) or GuestNotFound when the guest cannot reserve at the start. */
    void assertCanReserve(UUID guestId, Instant start);
}
