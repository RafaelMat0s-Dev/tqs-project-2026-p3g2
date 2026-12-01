package pt.marazul.identity.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import pt.marazul.cucumber.MutableClock;
import pt.marazul.identity.domain.AgePolicy;
import pt.marazul.identity.domain.Guest;
import pt.marazul.identity.domain.IdentityRuleViolation;
import pt.marazul.identity.domain.Stay;
import pt.marazul.identity.infrastructure.InMemoryGuestDirectory;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MinorAuthorizationServiceTest {
    private final InMemoryGuestDirectory directory = new InMemoryGuestDirectory();
    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-01T12:00:00Z"), ZoneOffset.UTC);
    private final MinorAuthorizationService service =
            new MinorAuthorizationService(directory, () -> new AgePolicy(16, 18), clock);
    private Stay stay;
    private Guest marta;
    private Guest duarte;

    private Guest guest(Stay s, String ref, String birth) {
        Guest g = new Guest(UUID.randomUUID(), s.id(), ref, ref, LocalDate.parse(birth), ref, null, null);
        directory.save(g);
        return g;
    }

    @BeforeEach
    void setUp() {
        stay = new Stay(UUID.randomUUID(), "A", Instant.parse("2026-11-30T15:00:00Z"),
                Instant.parse("2026-12-05T11:00:00Z"));
        directory.save(stay);
        marta = guest(stay, "marta", "1990-04-12");
        duarte = guest(stay, "duarte", "2010-11-01");
    }

    @Test
    void authorizeStoresAuthorAndInstant() {
        Guest result = service.authorize(marta.id(), duarte.id());

        assertThat(result.authorization().authorizedBy()).isEqualTo(marta.id());
        assertThat(result.authorization().authorizedAt()).isEqualTo(clock.instant());
        assertThat(directory.findGuest(duarte.id()).orElseThrow().authorization()).isNotNull();
    }

    @Test
    void authorizeIsIdempotentAndKeepsTheOriginalAuthor() {
        service.authorize(marta.id(), duarte.id());
        Guest otherAdult = guest(stay, "pedro", "1980-01-01");
        clock.set(Instant.parse("2026-12-02T12:00:00Z"));

        Guest again = service.authorize(otherAdult.id(), duarte.id());

        assertThat(again.authorization().authorizedBy()).isEqualTo(marta.id());
        assertThat(again.authorization().authorizedAt()).isEqualTo(Instant.parse("2026-12-01T12:00:00Z"));
    }

    @Test
    void authorizingAMinorUnderSixteenIsBr14() {
        Guest ines = guest(stay, "ines", "2014-01-01");
        assertThatThrownBy(() -> service.authorize(marta.id(), ines.id())).isInstanceOf(IdentityRuleViolation.class);
    }

    @Test
    void authorizingAnAdultIsBr14() {
        Guest pedro = guest(stay, "pedro", "1980-01-01");
        assertThatThrownBy(() -> service.authorize(marta.id(), pedro.id())).isInstanceOf(IdentityRuleViolation.class);
    }

    @Test
    void adultOfAnotherStayIsBr14() {
        Stay other = new Stay(UUID.randomUUID(), "B", stay.checkIn(), stay.checkOut());
        directory.save(other);
        Guest stranger = guest(other, "x", "1980-01-01");
        assertThatThrownBy(() -> service.authorize(stranger.id(), duarte.id()))
                .isInstanceOf(IdentityRuleViolation.class);
    }

    @Test
    void minorAuthorizerIsBr14() {
        Guest teen = guest(stay, "teen", "2009-06-01");
        assertThatThrownBy(() -> service.authorize(teen.id(), duarte.id())).isInstanceOf(IdentityRuleViolation.class);
    }

    @Test
    void unknownOrRemovedMinorIsNotFound() {
        assertThatThrownBy(() -> service.authorize(marta.id(), UUID.randomUUID())).isInstanceOf(GuestNotFound.class);
        directory.save(duarte.removedAt(clock.instant()));
        assertThatThrownBy(() -> service.authorize(marta.id(), duarte.id())).isInstanceOf(GuestNotFound.class);
        assertThatThrownBy(() -> service.revoke(marta.id(), duarte.id())).isInstanceOf(GuestNotFound.class);
    }

    @Test
    void unknownAuthorizerIsNotFound() {
        assertThatThrownBy(() -> service.authorize(UUID.randomUUID(), duarte.id())).isInstanceOf(GuestNotFound.class);
    }

    @Test
    void revokeByAnyAdultOfTheStayRemovesTheAuthorization() {
        service.authorize(marta.id(), duarte.id());
        Guest pedro = guest(stay, "pedro", "1980-01-01");

        service.revoke(pedro.id(), duarte.id());

        assertThat(directory.findGuest(duarte.id()).orElseThrow().authorization()).isNull();
        service.revoke(pedro.id(), duarte.id());
    }

    @Test
    void revokeByAMinorIsBr14() {
        Guest teen = guest(stay, "teen", "2009-06-01");
        assertThatThrownBy(() -> service.revoke(teen.id(), duarte.id())).isInstanceOf(IdentityRuleViolation.class);
    }

    @Test
    void ageIsCountedInLisbonTime() {
        // 2026-12-31T23:30Z is already 2027-01-01 only in zones ahead of UTC; Lisbon is UTC+0 in winter.
        Guest turning = guest(stay, "turning", "2011-01-01");
        clock.set(Instant.parse("2026-12-31T23:30:00Z"));
        assertThatThrownBy(() -> service.authorize(marta.id(), turning.id())).isInstanceOf(IdentityRuleViolation.class);
        clock.set(Instant.parse("2027-01-01T00:00:00Z"));
        assertThat(service.authorize(marta.id(), turning.id()).authorization()).isNotNull();
    }
}
