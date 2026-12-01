package pt.marazul.identity.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class GuestTest {
    private final Guest guest = new Guest(UUID.randomUUID(), UUID.randomUUID(), "duarte", "Duarte",
            LocalDate.of(2010, 1, 1), "h", null, null);

    @Test
    void removalAndReactivation() {
        Guest removed = guest.removedAt(Instant.parse("2026-12-01T10:00:00Z"));
        assertThat(removed.isActive()).isFalse();
        assertThat(removed.reactivated().isActive()).isTrue();
    }

    @Test
    void authorizationAndRevocation() {
        UUID adult = UUID.randomUUID();
        Instant at = Instant.parse("2026-12-01T10:00:00Z");
        Guest authorized = guest.authorizedBy(adult, at);
        assertThat(authorized.authorization()).isEqualTo(new MinorAuthorization(adult, at));
        assertThat(authorized.withoutAuthorization().authorization()).isNull();
    }

    @Test
    void updatesDetailsAndCodeHashKeepingTheRest() {
        Guest changed = guest.withDetails("Duarte M.", LocalDate.of(2009, 5, 5)).withCodeHash("novo");
        assertThat(changed.name()).isEqualTo("Duarte M.");
        assertThat(changed.birthDate()).isEqualTo(LocalDate.of(2009, 5, 5));
        assertThat(changed.codeHash()).isEqualTo("novo");
        assertThat(changed.id()).isEqualTo(guest.id());
        assertThat(changed.ref()).isEqualTo("duarte");
    }
}
