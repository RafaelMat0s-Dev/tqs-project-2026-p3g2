package pt.marazul.identity.application;

import org.junit.jupiter.api.Test;
import pt.marazul.identity.domain.AgePolicy;
import pt.marazul.identity.domain.Guest;
import pt.marazul.identity.domain.IdentityRuleViolation;
import pt.marazul.identity.domain.Stay;
import pt.marazul.identity.infrastructure.InMemoryGuestDirectory;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GuestEligibilityTest {
    private static final Instant START = Instant.parse("2026-12-02T10:00:00Z");
    private final InMemoryGuestDirectory directory = new InMemoryGuestDirectory();
    private final GuestEligibility eligibility = new GuestEligibility(directory, () -> new AgePolicy(16, 18),
            Duration.ofHours(2));
    private final Stay stay = new Stay(UUID.randomUUID(), "A", Instant.parse("2026-12-01T15:00:00Z"),
            Instant.parse("2026-12-05T11:00:00Z"));

    private Guest guest(String birth) {
        directory.save(stay);
        Guest g = new Guest(UUID.randomUUID(), stay.id(), "r", "N", LocalDate.parse(birth), "h", null, null);
        directory.save(g);
        return g;
    }

    @Test
    void adultIsEligible() {
        Guest g = guest("1990-01-01");
        assertThatCode(() -> eligibility.assertCanReserve(g.id(), START)).doesNotThrowAnyException();
    }

    @Test
    void unauthorizedMinorIsBr14() {
        Guest g = guest("2010-01-01");
        assertThatThrownBy(() -> eligibility.assertCanReserve(g.id(), START)).isInstanceOf(IdentityRuleViolation.class);
    }

    @Test
    void outsideTheWindowIsBr13() {
        Guest g = guest("1990-01-01");
        assertThatThrownBy(() -> eligibility.assertCanReserve(g.id(), Instant.parse("2026-11-01T10:00:00Z")))
                .isInstanceOf(IdentityRuleViolation.class);
    }

    @Test
    void unknownRemovedOrOrphanGuestIsNotFound() {
        assertThatThrownBy(() -> eligibility.assertCanReserve(UUID.randomUUID(), START))
                .isInstanceOf(GuestNotFound.class);
        Guest removed = guest("1990-01-01");
        directory.save(removed.removedAt(START));
        assertThatThrownBy(() -> eligibility.assertCanReserve(removed.id(), START)).isInstanceOf(GuestNotFound.class);
        Guest orphan = new Guest(UUID.randomUUID(), UUID.randomUUID(), "o", "O", LocalDate.of(1990, 1, 1), "x", null, null);
        directory.save(orphan);
        assertThatThrownBy(() -> eligibility.assertCanReserve(orphan.id(), START)).isInstanceOf(GuestNotFound.class);
    }
}
