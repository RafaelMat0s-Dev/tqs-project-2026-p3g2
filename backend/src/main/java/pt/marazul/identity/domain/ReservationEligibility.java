package pt.marazul.identity.domain;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

public final class ReservationEligibility {
    private ReservationEligibility() { }

    public static void check(Stay stay, Guest guest, AgePolicy policy, Instant start, ZoneId zone,
                             Duration checkoutGrace) {
        GuestAccessWindow window = stay.accessWindow(checkoutGrace);
        if (!window.allowsLoginAt(start)) {
            throw window.closed();
        }
        LocalDate day = start.atZone(zone).toLocalDate();
        switch (policy.categorize(guest.birthDate(), day)) {
            case TOO_YOUNG -> throw new IdentityRuleViolation("BR14",
                    "É preciso ter pelo menos " + policy.minimumAge() + " anos para reservar.");
            case NEEDS_AUTHORIZATION -> {
                if (guest.authorization() == null) {
                    throw new IdentityRuleViolation("BR14",
                            "Um adulto da estadia tem de autorizar este menor a reservar.");
                }
            }
            case ADULT -> { }
        }
    }
}
