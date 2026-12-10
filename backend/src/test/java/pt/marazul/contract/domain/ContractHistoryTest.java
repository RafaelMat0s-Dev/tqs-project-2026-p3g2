package pt.marazul.contract.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import pt.marazul.shared.domain.BusinessRuleViolation;
import pt.marazul.support.ContractFixtures;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ContractHistoryTest {
    private static final Instant V2_FROM = Instant.parse("2026-12-01T09:00:00Z");
    private static final Instant V3_FROM = Instant.parse("2026-12-10T00:00:00Z");
    private static final Instant NOW = V2_FROM;

    private final ContractVersion v1 = ContractFixtures.v1();
    private final ContractVersion v2 = new ContractVersion(2, V2_FROM, ContractFixtures.terms().perMinuteCents(7).build());
    private final ContractVersion v3 = new ContractVersion(3, V3_FROM, ContractFixtures.terms().perMinuteCents(9).build());
    private final ContractHistory history = new ContractHistory(List.of(v3, v1, v2));

    @ParameterizedTest(name = "em {0} está em vigor a versão {1}")
    @CsvSource({
            "1970-01-01T00:00:00Z, 1",
            "2026-12-01T08:59:59Z, 1",
            "2026-12-01T09:00:00Z, 2",
            "2026-12-01T09:00:01Z, 2",
            "2026-12-09T23:59:59Z, 2",
            "2026-12-10T00:00:00Z, 3",
            "2030-01-01T00:00:00Z, 3"})
    void picksTheVersionInForceAtTheInstant(String instant, int expected) {
        Clock clock = Clock.fixed(Instant.parse(instant), ZoneOffset.UTC);

        assertThat(history.inForceAt(clock.instant())).get().extracting(ContractVersion::number).isEqualTo(expected);
    }

    @Test
    void noVersionIsInForceBeforeTheFirstOne() {
        assertThat(history.inForceAt(Instant.parse("1969-12-31T23:59:59Z"))).isEmpty();
    }

    @Test
    void findsAVersionByItsNumber() {
        assertThat(history.byNumber(2)).contains(v2);
        assertThat(history.byNumber(4)).isEmpty();
        assertThat(history.byNumber(0)).isEmpty();
    }

    @Test
    void publishingAssignsTheNextNumberAndLeavesThePastUntouched() {
        Instant next = Instant.parse("2026-12-20T10:00:00Z");
        ContractTerms terms = ContractFixtures.terms().depositCents(3000).build();

        ContractVersion published = history.publish(terms, next, NOW);

        assertThat(published).isEqualTo(new ContractVersion(4, next, terms, null, NOW));
        assertThat(history.versions()).containsExactly(v1, v2, v3);
        assertThat(history.byNumber(1).orElseThrow().terms().perMinuteCents()).isEqualTo(5);
    }

    @Test
    void publishingRecordsTheAuthorAndDiffsChangesBetweenVersions() {
        Instant t1 = Instant.parse("2026-11-05T10:00:00Z");
        Instant t2 = Instant.parse("2026-11-12T10:00:00Z");
        Instant t3 = Instant.parse("2026-11-20T10:00:00Z");
        ContractHistory novHistory = new ContractHistory(List.of(v1));
        ContractVersion nov2 = novHistory.publish(v1.terms().withUsageRules(180, 16, 18), t1, t1, "helena@marazul.test");
        novHistory = new ContractHistory(List.of(v1, nov2));
        ContractVersion nov3 = novHistory.publish(nov2.terms().withUsageRules(180, 15, 18), t2, t2, "helena@marazul.test");
        novHistory = new ContractHistory(List.of(v1, nov2, nov3));
        ContractVersion nov4 = novHistory.publish(nov3.terms().withUsageRules(210, 15, 19), t3, t3, "sofia@marazul.test");
        novHistory = new ContractHistory(List.of(v1, nov2, nov3, nov4));

        assertThat(nov4.author()).isEqualTo("sofia@marazul.test");
        assertThat(nov4.publishedAt()).isEqualTo(t3);
        assertThat(novHistory.changesFor(1)).isEmpty();
        assertThat(novHistory.changesFor(99)).isEmpty();
        assertThat(novHistory.changesFor(2)).containsExactly(new ContractChange("maxDurationMinutes", "240", "180"));
        assertThat(novHistory.changesFor(3)).containsExactly(new ContractChange("minimumAge", "16", "15"));
        assertThat(novHistory.changesFor(4)).containsExactly(
                new ContractChange("maxDurationMinutes", "180", "210"),
                new ContractChange("adultAge", "18", "19"));
    }

    @Test
    void diffDetectsChangesAcrossAllContractFields() {
        ContractTerms base = ContractFixtures.v1Terms();
        ContractTerms modified = new ContractTerms(200, 8, 3000, 15, 10, 3000, 5, 25, 75, 30, 20, 180, 15, 19,
                160, 7, 180, LocalTime.of(19, 0), 20);

        assertThat(ContractHistory.diff(base, modified)).hasSize(19);
        assertThat(ContractHistory.diff(base, base)).isEmpty();
    }

    @Test
    void theFirstPublicationIsVersionOne() {
        ContractVersion published = new ContractHistory(List.of()).publish(ContractFixtures.v1Terms(), V2_FROM, NOW);

        assertThat(published.number()).isEqualTo(1);
    }

    @ParameterizedTest(name = "publicar com efeito em {0} viola BR10")
    @CsvSource({"2026-12-10T00:00:00Z", "2026-12-09T23:59:59Z", "1970-01-01T00:00:00Z"})
    void publishingNeedsAnEffectiveDateAfterTheLatestVersion(String effectiveFrom) {
        assertThatThrownBy(() -> history.publish(ContractFixtures.v1Terms(), Instant.parse(effectiveFrom), NOW))
                .isInstanceOfSatisfying(BusinessRuleViolation.class, error -> assertThat(error.rule()).isEqualTo("BR10"));
    }

    @Test
    void publishingJustAfterTheLatestVersionIsAccepted() {
        assertThat(history.publish(ContractFixtures.v1Terms(), V3_FROM.plusSeconds(1), NOW).number()).isEqualTo(4);
    }

    @ParameterizedTest(name = "publicada em 2026-12-01T09:00:00Z com efeito em {0} é aceite")
    @CsvSource({"2026-12-01T09:00:00Z", "2026-12-01T09:00:00.000000001Z", "2026-12-01T09:00:01Z"})
    void anEffectiveDateFromThePublicationInstantOnIsAccepted(String effectiveFrom) {
        ContractHistory onlyV1 = new ContractHistory(List.of(v1));

        assertThat(onlyV1.publish(ContractFixtures.v1Terms(), Instant.parse(effectiveFrom), NOW).number()).isEqualTo(2);
    }

    @ParameterizedTest(name = "publicada em 2026-12-01T09:00:00Z com efeito em {0} viola BR10")
    @CsvSource({"2026-12-01T08:59:59.999999999Z", "2026-12-01T08:59:59Z", "1970-01-02T00:00:00Z"})
    void anEffectiveDateBeforeThePublicationInstantIsRejected(String effectiveFrom) {
        ContractHistory onlyV1 = new ContractHistory(List.of(v1));

        assertThatThrownBy(() -> onlyV1.publish(ContractFixtures.v1Terms(), Instant.parse(effectiveFrom), NOW))
                .isInstanceOfSatisfying(BusinessRuleViolation.class, error -> {
                    assertThat(error.rule()).isEqualTo("BR10");
                    assertThat(error).hasMessageContaining("passado");
                });
    }

    @Test
    void versionsCannotBeChangedThroughTheHistory() {
        assertThatThrownBy(() -> history.versions().add(v1)).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void rejectsGapsInTheNumbering() {
        assertThatThrownBy(() -> new ContractHistory(List.of(v1, v3))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsEffectiveDatesThatDoNotIncrease() {
        ContractVersion sameDate = new ContractVersion(2, ContractFixtures.V1_EFFECTIVE_FROM, ContractFixtures.v1Terms());

        assertThatThrownBy(() -> new ContractHistory(List.of(v1, sameDate))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aVersionNeedsAPositiveNumberAnEffectiveDateAndTerms() {
        assertThatThrownBy(() -> new ContractVersion(0, V2_FROM, ContractFixtures.v1Terms()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ContractVersion(1, null, ContractFixtures.v1Terms()))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ContractVersion(1, V2_FROM, null)).isInstanceOf(NullPointerException.class);
    }
}
