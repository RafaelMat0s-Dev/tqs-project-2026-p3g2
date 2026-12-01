package pt.marazul.identity.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MinorAuthorizationRulesTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 1);
    private final MinorAuthorizationRules rules = new MinorAuthorizationRules(new AgePolicy(16, 18));
    private final UUID stay = UUID.randomUUID();

    private Guest guest(UUID stayId, String birth) {
        return new Guest(UUID.randomUUID(), stayId, "r", "N", LocalDate.parse(birth), "h", null, null);
    }

    @Test
    void adultCanAuthorizeASixteenYearOldOfTheSameStay() {
        assertThatCode(() -> rules.checkCanAuthorize(guest(stay, "1990-01-01"), guest(stay, "2010-11-01"), TODAY))
                .doesNotThrowAnyException();
    }

    @ParameterizedTest(name = "menor nascido a {0}")
    @CsvSource({"2010-12-02", "2012-01-01", "2008-12-01", "1990-01-01"})
    void minorOutsideSixteenToSeventeenIsBr14(String birth) {
        assertThatThrownBy(() -> rules.checkCanAuthorize(guest(stay, "1990-01-01"), guest(stay, birth), TODAY))
                .isInstanceOf(IdentityRuleViolation.class)
                .satisfies(e -> assertThat(((IdentityRuleViolation) e).rule()).isEqualTo("BR14"));
    }

    @Test
    void sixteenTodayIsAccepted() {
        assertThatCode(() -> rules.checkCanAuthorize(guest(stay, "1990-01-01"), guest(stay, "2010-12-01"), TODAY))
                .doesNotThrowAnyException();
    }

    @Test
    void authorizerThatIsNotAdultIsBr14() {
        assertThatThrownBy(() -> rules.checkCanAuthorize(guest(stay, "2009-01-01"), guest(stay, "2010-11-01"), TODAY))
                .isInstanceOf(IdentityRuleViolation.class);
    }

    @Test
    void authorizerOfAnotherStayIsBr14() {
        assertThatThrownBy(() -> rules.checkCanAuthorize(guest(UUID.randomUUID(), "1990-01-01"),
                guest(stay, "2010-11-01"), TODAY)).isInstanceOf(IdentityRuleViolation.class);
    }

    @Test
    void revokeNeedsAnAdultOfTheSameStayButAnyMinorAge() {
        assertThatCode(() -> rules.checkCanRevoke(guest(stay, "1990-01-01"), guest(stay, "2015-01-01"), TODAY))
                .doesNotThrowAnyException();
        assertThatThrownBy(() -> rules.checkCanRevoke(guest(stay, "2009-01-01"), guest(stay, "2010-11-01"), TODAY))
                .isInstanceOf(IdentityRuleViolation.class);
        assertThatThrownBy(() -> rules.checkCanRevoke(guest(UUID.randomUUID(), "1990-01-01"),
                guest(stay, "2010-11-01"), TODAY)).isInstanceOf(IdentityRuleViolation.class);
    }
}
