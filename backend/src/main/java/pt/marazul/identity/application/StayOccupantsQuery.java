package pt.marazul.identity.application;

import org.springframework.stereotype.Service;
import pt.marazul.identity.domain.AgeCategory;
import pt.marazul.identity.domain.AgePolicy;
import pt.marazul.identity.domain.Guest;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

@Service
public class StayOccupantsQuery {
    private static final ZoneId ZONE = ZoneId.of("Europe/Lisbon");

    private final GuestDirectory directory;
    private final AgeRulesPort ageRules;
    private final Clock clock;

    public StayOccupantsQuery(GuestDirectory directory, AgeRulesPort ageRules, Clock clock) {
        this.directory = directory;
        this.ageRules = ageRules;
        this.clock = clock;
    }

    public StayOccupants forGuest(UUID guestId) {
        Guest me = directory.findGuest(guestId).filter(Guest::isActive).orElseThrow(GuestNotFound::new);
        AgePolicy policy = ageRules.policy();
        LocalDate today = LocalDate.now(clock.withZone(ZONE));
        List<StayOccupants.Occupant> occupants = directory.findGuestsByStay(me.stayId()).stream()
                .filter(Guest::isActive)
                .map(g -> toOccupant(g, policy, today))
                .toList();
        boolean adult = policy.categorize(me.birthDate(), today) == AgeCategory.ADULT;
        return new StayOccupants(new StayOccupants.Me(me.id(), adult), occupants);
    }

    private static StayOccupants.Occupant toOccupant(Guest guest, AgePolicy policy, LocalDate today) {
        AgeCategory category = policy.categorize(guest.birthDate(), today);
        return new StayOccupants.Occupant(guest.id(), guest.name(), category != AgeCategory.ADULT,
                category == AgeCategory.NEEDS_AUTHORIZATION, category == AgeCategory.TOO_YOUNG,
                guest.authorization() != null);
    }
}
