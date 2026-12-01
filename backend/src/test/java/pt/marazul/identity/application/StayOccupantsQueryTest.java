package pt.marazul.identity.application;

import org.junit.jupiter.api.Test;
import pt.marazul.cucumber.MutableClock;
import pt.marazul.identity.domain.AgePolicy;
import pt.marazul.identity.domain.Guest;
import pt.marazul.identity.domain.Stay;
import pt.marazul.identity.infrastructure.InMemoryGuestDirectory;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StayOccupantsQueryTest {
    private final InMemoryGuestDirectory directory = new InMemoryGuestDirectory();
    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-01T12:00:00Z"), ZoneOffset.UTC);
    private final StayOccupantsQuery query = new StayOccupantsQuery(directory, () -> new AgePolicy(16, 18), clock);
    private final Stay stay = new Stay(UUID.randomUUID(), "A", Instant.parse("2026-11-30T15:00:00Z"),
            Instant.parse("2026-12-05T11:00:00Z"));

    private Guest guest(String ref, String birth) {
        Guest g = new Guest(UUID.randomUUID(), stay.id(), ref, ref, LocalDate.parse(birth), ref, null, null);
        directory.save(g);
        return g;
    }

    @Test
    void listsActiveOccupantsWithFlagsIncludingMe() {
        directory.save(stay);
        Guest marta = guest("marta", "1990-04-12");
        Guest duarte = guest("duarte", "2010-11-01");
        Guest authorized = guest("tomas", "2009-01-01");
        directory.save(authorized.authorizedBy(marta.id(), clock.instant()));
        guest("ines", "2014-01-01");
        directory.save(guest("gone", "1980-01-01").removedAt(clock.instant()));

        StayOccupants result = query.forGuest(marta.id());

        assertThat(result.me()).isEqualTo(new StayOccupants.Me(marta.id(), true));
        assertThat(result.occupants()).hasSize(4).extracting(StayOccupants.Occupant::name)
                .containsExactlyInAnyOrder("marta", "duarte", "tomas", "ines");
        assertThat(result.occupants()).filteredOn(o -> o.id().equals(duarte.id())).singleElement()
                .isEqualTo(new StayOccupants.Occupant(duarte.id(), "duarte", true, true, false, false));
        assertThat(result.occupants()).filteredOn(o -> o.name().equals("tomas")).singleElement()
                .satisfies(o -> assertThat(o.authorized()).isTrue());
        assertThat(result.occupants()).filteredOn(o -> o.name().equals("ines")).singleElement()
                .satisfies(o -> {
                    assertThat(o.tooYoung()).isTrue();
                    assertThat(o.canBeAuthorized()).isFalse();
                });
        assertThat(result.occupants()).filteredOn(o -> o.name().equals("marta")).singleElement()
                .satisfies(o -> assertThat(o.minor()).isFalse());
    }

    @Test
    void meIsNotAdultForAMinor() {
        directory.save(stay);
        Guest duarte = guest("duarte", "2010-11-01");
        assertThat(query.forGuest(duarte.id()).me().adult()).isFalse();
    }

    @Test
    void unknownOrRemovedGuestIsNotFound() {
        directory.save(stay);
        Guest gone = guest("gone", "1980-01-01");
        directory.save(gone.removedAt(clock.instant()));
        assertThatThrownBy(() -> query.forGuest(UUID.randomUUID())).isInstanceOf(GuestNotFound.class);
        assertThatThrownBy(() -> query.forGuest(gone.id())).isInstanceOf(GuestNotFound.class);
    }
}
