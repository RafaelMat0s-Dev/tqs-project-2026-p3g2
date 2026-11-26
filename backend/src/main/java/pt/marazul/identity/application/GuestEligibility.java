package pt.marazul.identity.application;

import org.springframework.stereotype.Service;
import pt.marazul.identity.domain.Guest;
import pt.marazul.identity.domain.ReservationEligibility;
import pt.marazul.identity.domain.Stay;

import java.time.Instant;
import java.time.ZoneId;
import java.util.UUID;

@Service
public class GuestEligibility {
    private static final ZoneId ZONE = ZoneId.of("Europe/Lisbon");

    private final GuestDirectory directory;
    private final AgeRulesPort ageRules;

    public GuestEligibility(GuestDirectory directory, AgeRulesPort ageRules) {
        this.directory = directory;
        this.ageRules = ageRules;
    }

    public void assertCanReserve(UUID guestId, Instant start) {
        Guest guest = directory.findGuest(guestId).filter(Guest::isActive).orElseThrow(GuestNotFound::new);
        Stay stay = directory.findStay(guest.stayId()).orElseThrow(GuestNotFound::new);
        ReservationEligibility.check(stay, guest, ageRules.policy(), start, ZONE);
    }
}
