package pt.marazul.identity.application;

import org.junit.jupiter.api.Test;
import pt.marazul.cucumber.MutableClock;
import pt.marazul.identity.domain.Guest;
import pt.marazul.identity.domain.OccupantDraft;
import pt.marazul.identity.domain.StayDraft;
import pt.marazul.identity.infrastructure.InMemoryGuestDirectory;
import pt.marazul.identity.infrastructure.HmacCodeHasher;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StayImportServiceTest {
    private static final Instant IN = Instant.parse("2026-12-01T15:00:00Z");
    private static final Instant OUT = Instant.parse("2026-12-05T11:00:00Z");

    private final InMemoryGuestDirectory directory = new InMemoryGuestDirectory();
    private final HmacCodeHasher hasher = new HmacCodeHasher("test-pepper-with-at-least-32-bytes-long");
    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-01T12:00:00Z"), ZoneOffset.UTC);
    private final AtomicInteger counter = new AtomicInteger();
    private CodeGenerator generator = (stay, occupant) -> "CODE-" + counter.incrementAndGet();
    private StayImportService service() {
        return new StayImportService(directory, generator, hasher, clock);
    }

    private static OccupantDraft occ(String ref, boolean reset) {
        return new OccupantDraft(ref, ref.toUpperCase(), LocalDate.of(1990, 1, 1), reset);
    }

    private static StayDraft stay(String ref, Instant out, OccupantDraft... occupants) {
        return new StayDraft(ref, IN, out, List.of(occupants));
    }

    @Test
    void createsStaysAndIssuesOneCodePerNewOccupant() {
        StayImportResult result = service().importStays(List.of(
                stay("A", OUT, occ("marta", false), occ("pedro", false)), stay("B", OUT, occ("ines", false))));

        assertThat(result.created()).isEqualTo(2);
        assertThat(result.updated()).isZero();
        assertThat(result.occupantsRemoved()).isZero();
        assertThat(result.codes()).hasSize(3).extracting(IssuedCode::code).doesNotHaveDuplicates();
        IssuedCode first = result.codes().get(0);
        assertThat(directory.findByCodeHash(hasher.hash(first.code()))).isPresent()
                .get().extracting(Guest::ref).isEqualTo("marta");
        assertThat(first.toString()).doesNotContain(first.code());
    }

    @Test
    void reimportUpdatesTheStayKeepsCodesAndDoesNotReturnThem() {
        StayImportResult first = service().importStays(List.of(stay("A", OUT, occ("marta", false))));
        Instant newOut = OUT.plusSeconds(86400);

        StayImportResult second = service().importStays(List.of(stay("A", newOut, occ("marta", false))));

        assertThat(second.created()).isZero();
        assertThat(second.updated()).isEqualTo(1);
        assertThat(second.codes()).isEmpty();
        assertThat(directory.findStayByExternalRef("A").orElseThrow().checkOut()).isEqualTo(newOut);
        assertThat(directory.findByCodeHash(hasher.hash(first.codes().get(0).code()))).isPresent();
    }

    @Test
    void reimportUpdatesNameAndBirthDate() {
        service().importStays(List.of(stay("A", OUT, occ("marta", false))));
        service().importStays(List.of(stay("A", OUT,
                new OccupantDraft("marta", "Marta Silva", LocalDate.of(1985, 5, 5), false))));

        Guest guest = directory.findGuestsByStay(directory.findStayByExternalRef("A").orElseThrow().id()).get(0);
        assertThat(guest.name()).isEqualTo("Marta Silva");
        assertThat(guest.birthDate()).isEqualTo(LocalDate.of(1985, 5, 5));
    }

    @Test
    void resetCodeIssuesANewCodeAndInvalidatesTheOldOne() {
        StayImportResult first = service().importStays(List.of(stay("A", OUT, occ("marta", false))));

        StayImportResult second = service().importStays(List.of(stay("A", OUT, occ("marta", true))));

        assertThat(second.codes()).hasSize(1);
        assertThat(directory.findByCodeHash(hasher.hash(first.codes().get(0).code()))).isEmpty();
        assertThat(directory.findByCodeHash(hasher.hash(second.codes().get(0).code()))).isPresent();
    }

    @Test
    void occupantMissingFromTheFileIsRemovedAndLaterReactivatedWithTheOldCode() {
        StayImportResult first = service().importStays(List.of(
                stay("A", OUT, occ("marta", false), occ("pedro", false))));
        String pedroCode = first.codes().get(1).code();

        StayImportResult removal = service().importStays(List.of(stay("A", OUT, occ("marta", false))));
        assertThat(removal.occupantsRemoved()).isEqualTo(1);
        assertThat(directory.findByCodeHash(hasher.hash(pedroCode))).isEmpty();

        StayImportResult again = service().importStays(List.of(
                stay("A", OUT, occ("marta", false), occ("pedro", false))));
        assertThat(again.occupantsRemoved()).isZero();
        assertThat(again.codes()).isEmpty();
        assertThat(directory.findByCodeHash(hasher.hash(pedroCode))).isPresent();
    }

    @Test
    void removingAnAlreadyRemovedOccupantDoesNotCountTwice() {
        service().importStays(List.of(stay("A", OUT, occ("marta", false), occ("pedro", false))));
        service().importStays(List.of(stay("A", OUT, occ("marta", false))));

        assertThat(service().importStays(List.of(stay("A", OUT, occ("marta", false)))).occupantsRemoved()).isZero();
    }

    @Test
    void authorizationsSurviveAReimport() {
        service().importStays(List.of(stay("A", OUT, occ("marta", false), occ("duarte", false))));
        var stayId = directory.findStayByExternalRef("A").orElseThrow().id();
        Guest duarte = directory.findGuestsByStay(stayId).stream().filter(g -> g.ref().equals("duarte")).findFirst()
                .orElseThrow();
        directory.save(duarte.authorizedBy(java.util.UUID.randomUUID(), IN));

        service().importStays(List.of(stay("A", OUT, occ("marta", false), occ("duarte", false))));

        assertThat(directory.findGuest(duarte.id()).orElseThrow().authorization()).isNotNull();
    }

    @Test
    void staysNotInTheFileAreUntouched() {
        service().importStays(List.of(stay("A", OUT, occ("marta", false))));
        StayImportResult result = service().importStays(List.of(stay("B", OUT, occ("pedro", false))));

        assertThat(result.occupantsRemoved()).isZero();
        assertThat(directory.findGuestsByStay(directory.findStayByExternalRef("A").orElseThrow().id()).get(0)
                .isActive()).isTrue();
    }

    @Test
    void invalidFileSavesNothing() {
        StayDraft bad = new StayDraft("A", OUT, IN, List.of(occ("marta", false)));
        StayDraft good = stay("B", OUT, occ("pedro", false));

        assertThatThrownBy(() -> service().importStays(List.of(good, bad))).isInstanceOf(InvalidStayImport.class)
                .satisfies(e -> assertThat(((InvalidStayImport) e).errors()).hasSize(1));
        assertThat(directory.findStayByExternalRef("B")).isEmpty();
    }

    @Test
    void collisionRegeneratesTheCode() {
        service().importStays(List.of(stay("A", OUT, occ("marta", false))));
        Queue<String> codes = new ArrayDeque<>(List.of("CODE-1", "CODE-1", "FRESH-ONE"));
        generator = (stay, occupant) -> codes.remove();

        StayImportResult result = service().importStays(List.of(stay("B", OUT, occ("pedro", false))));

        assertThat(result.codes()).singleElement().satisfies(c -> assertThat(c.code()).isEqualTo("FRESH-ONE"));
    }

    @Test
    void collisionWithinTheSameImportIsAlsoAvoided() {
        Queue<String> codes = new ArrayDeque<>(List.of("SAME", "sa-me", "OTHER"));
        generator = (stay, occupant) -> codes.remove();

        StayImportResult result = service().importStays(List.of(
                stay("A", OUT, occ("marta", false), occ("pedro", false))));

        assertThat(result.codes()).extracting(IssuedCode::code).containsExactly("SAME", "OTHER");
    }

    @Test
    void fiveCollisionsGiveUp() {
        service().importStays(List.of(stay("A", OUT, occ("marta", false))));
        generator = (stay, occupant) -> "CODE-1";

        assertThatThrownBy(() -> service().importStays(List.of(stay("B", OUT, occ("pedro", false)))))
                .isInstanceOf(IllegalStateException.class).hasMessageNotContaining("CODE-1");
    }
}
