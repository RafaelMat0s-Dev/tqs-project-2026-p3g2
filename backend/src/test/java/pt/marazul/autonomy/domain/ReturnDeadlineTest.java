package pt.marazul.autonomy.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import pt.marazul.shared.domain.BusinessRuleViolation;

class ReturnDeadlineTest {
    private static final ZoneId LISBON = ZoneId.of("Europe/Lisbon");
    private static final LocalTime SIX_PM = LocalTime.of(18, 0);
    private static final int MIRADOURO_METERS = 6200;
    private static final int SPEED_KMH = 15;

    @ParameterizedTest(name = "{0} m + {1} m a {2} km/h demoram {3} min")
    @CsvSource({
            "6200, 6200, 15, 50",
            "7500, 7500, 15, 60",
            "7501, 7500, 15, 61",
            "7499, 7500, 15, 60",
            "0, 0, 15, 0",
            "1, 0, 15, 1",
            "6200, 6200, 20, 38"
    })
    void roundTripMinutesAreRoundedUpToTheMinute(int outboundMeters, int returnMeters, int speedKmh, int expected) {
        assertThat(ReturnDeadline.roundTripMinutes(outboundMeters, returnMeters, speedKmh)).isEqualTo(expected);
    }

    @Test
    void theMiradouroRoundTripTakesFiftyMinutes() {
        assertThat(ReturnDeadline.roundTripMinutes(MIRADOURO_METERS, MIRADOURO_METERS, SPEED_KMH)).isEqualTo(50);
    }

    @ParameterizedTest(name = "velocidade {0} km/h é inválida")
    @CsvSource({"0", "-15"})
    void speedMustBePositive(int speedKmh) {
        assertThatThrownBy(() -> ReturnDeadline.roundTripMinutes(MIRADOURO_METERS, MIRADOURO_METERS, speedKmh))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest(name = "distâncias {0} m e {1} m são inválidas")
    @CsvSource({"-1, 6200", "6200, -1"})
    void distancesMustNotBeNegative(int outboundMeters, int returnMeters) {
        assertThatThrownBy(() -> ReturnDeadline.roundTripMinutes(outboundMeters, returnMeters, SPEED_KMH))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest(name = "desbloquear às {0} (Lisboa) com 50 min e hora-limite 18:00 é aceite")
    @CsvSource({"2026-12-10T17:10:00Z", "2026-12-10T17:09:59Z", "2026-12-10T09:00:00Z"})
    void unlockIsAcceptedWhenTheReturnIsAtOrBeforeTheDeadline(Instant unlockAt) {
        Instant now = Instant.now(Clock.fixed(unlockAt, LISBON));

        assertThatCode(() -> ReturnDeadline.checkUnlock(now, 50, SIX_PM, LISBON)).doesNotThrowAnyException();
    }

    @ParameterizedTest(name = "desbloquear às {0} (Lisboa) com 50 min e hora-limite 18:00 é recusado")
    @CsvSource({"2026-12-10T17:10:01Z", "2026-12-10T17:11:00Z", "2026-12-10T17:20:00Z", "2026-12-10T18:30:00Z"})
    void unlockIsRefusedWithBr5WhenTheReturnPassesTheDeadline(Instant unlockAt) {
        Instant now = Instant.now(Clock.fixed(unlockAt, LISBON));

        assertThatThrownBy(() -> ReturnDeadline.checkUnlock(now, 50, SIX_PM, LISBON))
                .isInstanceOf(BusinessRuleViolation.class)
                .extracting(violation -> ((BusinessRuleViolation) violation).rule())
                .isEqualTo("BR5");
    }

    @Test
    void theRefusalSaysTheExpectedReturnAndTheDeadline() {
        Instant now = Instant.now(Clock.fixed(Instant.parse("2026-12-10T17:11:00Z"), LISBON));

        assertThatThrownBy(() -> ReturnDeadline.checkUnlock(now, 50, SIX_PM, LISBON))
                .hasMessageContaining("18:01")
                .hasMessageContaining("18:00");
    }

    @ParameterizedTest(name = "no verão (UTC+1), desbloquear às {0} UTC é {1}")
    @CsvSource({"2026-07-10T16:10:00Z, true", "2026-07-10T16:11:00Z, false"})
    void theDeadlineIsReadInLisbonTimeAlsoInSummer(Instant unlockAt, boolean accepted) {
        Instant now = Instant.now(Clock.fixed(unlockAt, LISBON));

        if (accepted) {
            assertThatCode(() -> ReturnDeadline.checkUnlock(now, 50, SIX_PM, LISBON)).doesNotThrowAnyException();
        } else {
            assertThatThrownBy(() -> ReturnDeadline.checkUnlock(now, 50, SIX_PM, LISBON))
                    .isInstanceOf(BusinessRuleViolation.class);
        }
    }

    @ParameterizedTest(name = "com a hora-limite das 19:00, desbloquear às {0} é {1}")
    @CsvSource({"2026-12-10T18:05:00Z, true", "2026-12-10T18:11:00Z, false"})
    void aLaterDeadlineAllowsALaterUnlock(Instant unlockAt, boolean accepted) {
        Instant now = Instant.now(Clock.fixed(unlockAt, LISBON));
        LocalTime sevenPm = LocalTime.of(19, 0);

        if (accepted) {
            assertThatCode(() -> ReturnDeadline.checkUnlock(now, 50, sevenPm, LISBON)).doesNotThrowAnyException();
        } else {
            assertThatThrownBy(() -> ReturnDeadline.checkUnlock(now, 50, sevenPm, LISBON))
                    .isInstanceOf(BusinessRuleViolation.class);
        }
    }
}
