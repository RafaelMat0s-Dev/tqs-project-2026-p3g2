package pt.marazul.identity.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class StayImportValidatorTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 1);
    private static final Instant IN = Instant.parse("2026-12-01T15:00:00Z");
    private static final Instant OUT = Instant.parse("2026-12-05T11:00:00Z");
    private final StayImportValidator validator = new StayImportValidator();

    private static OccupantDraft occ(String ref, String birth) {
        return new OccupantDraft(ref, ref, LocalDate.parse(birth), false);
    }

    private static StayDraft stay(String ref, Instant in, Instant out, OccupantDraft... occupants) {
        return new StayDraft(ref, in, out, List.of(occupants));
    }

    @Test
    void validFileHasNoErrors() {
        assertThat(validator.validate(List.of(stay("A", IN, OUT, occ("m", "1990-01-01"))), TODAY)).isEmpty();
    }

    @Test
    void sameDayCheckInAndCheckOutIsAccepted() {
        assertThat(validator.validate(List.of(stay("A", IN, IN, occ("m", "1990-01-01"))), TODAY)).isEmpty();
    }

    @Test
    void emptyFileIsRejected() {
        assertThat(validator.validate(List.of(), TODAY)).singleElement()
                .satisfies(e -> assertThat(e.field()).isEqualTo("stays"));
    }

    @Test
    void checkOutBeforeCheckIn() {
        var errors = validator.validate(List.of(stay("A", OUT, IN, occ("m", "1990-01-01"))), TODAY);
        assertThat(errors).singleElement().satisfies(e -> {
            assertThat(e.field()).isEqualTo("checkOut");
            assertThat(e.index()).isZero();
            assertThat(e.externalRef()).isEqualTo("A");
        });
    }

    @Test
    void duplicateExternalRef() {
        var errors = validator.validate(List.of(stay("A", IN, OUT, occ("m", "1990-01-01")),
                stay("A", IN, OUT, occ("m", "1990-01-01"))), TODAY);
        assertThat(errors).singleElement().satisfies(e -> {
            assertThat(e.field()).isEqualTo("externalRef");
            assertThat(e.index()).isEqualTo(1);
        });
    }

    @Test
    void stayWithoutOccupants() {
        assertThat(validator.validate(List.of(stay("A", IN, OUT)), TODAY)).singleElement()
                .satisfies(e -> assertThat(e.field()).isEqualTo("occupants"));
    }

    @Test
    void duplicateOccupantRef() {
        assertThat(validator.validate(List.of(stay("A", IN, OUT, occ("m", "1990-01-01"), occ("m", "1991-01-01"))),
                TODAY)).singleElement().satisfies(e -> assertThat(e.field()).isEqualTo("occupants"));
    }

    @Test
    void birthDateInTheFutureButTodayIsFine() {
        assertThat(validator.validate(List.of(stay("A", IN, OUT, occ("m", "2026-12-01"))), TODAY)).isEmpty();
        assertThat(validator.validate(List.of(stay("A", IN, OUT, occ("m", "2026-12-02"))), TODAY)).singleElement()
                .satisfies(e -> assertThat(e.field()).isEqualTo("birthDate"));
    }

    @Test
    void returnsEveryErrorOfTheWholeFile() {
        var errors = validator.validate(List.of(
                stay("A", OUT, IN, occ("m", "2030-01-01")),
                stay("B", IN, OUT)), TODAY);
        assertThat(errors).hasSize(3);
    }
}
