package pt.marazul.identity.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ReservationEligibilityTest {
    private static final ZoneId LISBON = ZoneId.of("Europe/Lisbon");
    private static final Duration GRACE = Duration.ofHours(2);
    private static final Instant START = Instant.parse("2026-12-02T10:00:00Z");
    private final AgePolicy policy = new AgePolicy(16, 18);
    private final Stay stay = new Stay(UUID.randomUUID(), "ref", Instant.parse("2026-12-01T15:00:00Z"),
            Instant.parse("2026-12-05T11:00:00Z"));

    private Guest guest(String birth, boolean authorized) {
        Guest g = new Guest(UUID.randomUUID(), stay.id(), "r", "N", LocalDate.parse(birth), "h", null, null);
        return authorized ? g.authorizedBy(UUID.randomUUID(), START) : g;
    }

    @Test
    void adultInsideTheWindowIsEligible() {
        assertThatCode(() -> ReservationEligibility.check(stay, guest("1990-01-01", false), policy, START, LISBON, GRACE))
                .doesNotThrowAnyException();
    }

    @Test
    void outsideTheWindowIsBr13() {
        assertThatThrownBy(() -> ReservationEligibility.check(stay, guest("1990-01-01", false), policy,
                Instant.parse("2026-12-05T13:00:01Z"), LISBON, GRACE))
                .isInstanceOf(IdentityRuleViolation.class)
                .satisfies(e -> assertThat(((IdentityRuleViolation) e).rule()).isEqualTo("BR13"));
    }

    @ParameterizedTest(name = "check-out amanhã às 11h00, reserva para as {0}: aceite = {1}")
    @CsvSource({"13:00, true", "13:01, false", "13:30, false"})
    void br13ToleranceAfterCheckoutTomorrowAt11(String startTime, boolean accepted) {
        LocalDate tomorrow = LocalDate.of(2026, 12, 11);
        Stay endingTomorrow = new Stay(UUID.randomUUID(), "ref", Instant.parse("2026-12-09T15:00:00Z"),
                tomorrow.atTime(11, 0).atZone(LISBON).toInstant());
        Guest marta = new Guest(UUID.randomUUID(), endingTomorrow.id(), "r", "Marta", LocalDate.parse("1990-01-01"), "h", null, null);
        Instant start = tomorrow.atTime(LocalTime.parse(startTime)).atZone(LISBON).toInstant();
        var call = assertThatCode(() -> ReservationEligibility.check(endingTomorrow, marta, policy, start, LISBON, GRACE));
        if (accepted) {
            call.doesNotThrowAnyException();
        } else {
            call.isInstanceOfSatisfying(IdentityRuleViolation.class, error -> assertThat(error.rule()).isEqualTo("BR13"));
        }
    }

    @ParameterizedTest(name = "nascido a {0}, autorizado={1}, elegível={2}")
    @CsvSource({
            "2010-12-03, false, false",
            "2010-12-03, true, false",
            "2010-12-02, false, false",
            "2010-12-02, true, true",
            "2008-12-03, false, false",
            "2008-12-03, true, true",
            "2008-12-02, false, true"
    })
    void br14BoundariesAtTheReservationDate(String birth, boolean authorized, boolean eligible) {
        var call = org.assertj.core.api.Assertions.assertThatCode(
                () -> ReservationEligibility.check(stay, guest(birth, authorized), policy, START, LISBON, GRACE));
        if (eligible) {
            call.doesNotThrowAnyException();
        } else {
            call.isInstanceOf(IdentityRuleViolation.class);
        }
    }

    @Test
    void usesTheLocalDateOfTheZone() {
        Instant lateUtc = Instant.parse("2026-12-02T23:30:00Z");
        Stay wide = new Stay(UUID.randomUUID(), "r", Instant.parse("2026-12-01T00:00:00Z"),
                Instant.parse("2026-12-09T00:00:00Z"));
        Guest g = new Guest(UUID.randomUUID(), wide.id(), "r", "N", LocalDate.of(2008, 12, 2), "h", null, null);
        assertThatCode(() -> ReservationEligibility.check(wide, g, policy, lateUtc, LISBON, GRACE)).doesNotThrowAnyException();
        assertThatCode(() -> ReservationEligibility.check(wide, g, policy, lateUtc, ZoneId.of("Pacific/Kiritimati"), GRACE))
                .doesNotThrowAnyException();
    }
}
