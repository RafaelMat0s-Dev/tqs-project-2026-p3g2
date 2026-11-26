package pt.marazul.identity.domain;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class AgePolicyTest {
    private final AgePolicy policy = new AgePolicy(16, 18);

    @ParameterizedTest(name = "nascido a {0}, em {1} -> {2}")
    @CsvSource({
            "2010-03-02, 2026-03-01, TOO_YOUNG",
            "2010-03-02, 2026-03-02, NEEDS_AUTHORIZATION",
            "2008-03-02, 2026-03-01, NEEDS_AUTHORIZATION",
            "2008-03-02, 2026-03-02, ADULT",
            "2008-02-29, 2026-02-27, NEEDS_AUTHORIZATION",
            "2008-02-29, 2026-02-28, ADULT",
            "2008-02-29, 2024-02-28, TOO_YOUNG",
            "2008-02-29, 2024-02-29, NEEDS_AUTHORIZATION",
            "2020-01-01, 2026-01-01, TOO_YOUNG",
            "1990-04-12, 2026-12-01, ADULT"
    })
    void categorizesOnTheBoundaries(LocalDate birth, LocalDate on, AgeCategory expected) {
        assertThat(policy.categorize(birth, on)).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({"2008-02-29, 2026-02-27, false", "2008-02-29, 2026-02-28, true", "2008-02-29, 2026-03-01, true"})
    void hasAgeFollowsTheCivilCodeForLeapDays(LocalDate birth, LocalDate on, boolean expected) {
        assertThat(policy.hasAge(birth, on, 18)).isEqualTo(expected);
    }
}
