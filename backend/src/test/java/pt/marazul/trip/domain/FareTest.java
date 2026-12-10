package pt.marazul.trip.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import pt.marazul.shared.domain.BusinessRuleViolation;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FareTest {
    private final Fare contractV1 = new Fare(100, 5);

    @ParameterizedTest(name = "uma viagem de {0} s conta {1} minutos iniciados")
    @CsvSource({
            "0, 0",
            "1, 1",
            "59, 1",
            "60, 1",
            "61, 2",
            "1799, 30",
            "1800, 30",
            "1801, 31"
    })
    void everyStartedMinuteCounts(long seconds, long minutes) {
        assertThat(Fare.startedMinutes(Duration.ofSeconds(seconds))).isEqualTo(minutes);
    }

    @ParameterizedTest(name = "uma viagem de {0} s custa {1} cêntimos")
    @CsvSource({
            "0, 100",
            "1, 105",
            "60, 105",
            "61, 110",
            "1799, 250",
            "1800, 250",
            "1801, 255"
    })
    void theChargeIsTheUnlockFeePlusEveryStartedMinute(long seconds, long cents) {
        assertThat(contractV1.chargeCents(Duration.ofSeconds(seconds))).isEqualTo(cents);
    }

    @Test
    void thirtyMinutesUnderContractV1Cost250Cents() {
        assertThat(contractV1.chargeCents(Duration.ofMinutes(30))).isEqualTo(250);
    }

    @ParameterizedTest(name = "com {0} de desbloqueio e {1} por minuto, 10 min custam {2}")
    @CsvSource({
            "0, 7, 70",
            "150, 0, 150",
            "100, 5, 150"
    })
    void thePricesComeFromTheContract(int unlockFeeCents, int perMinuteCents, long cents) {
        assertThat(new Fare(unlockFeeCents, perMinuteCents).chargeCents(Duration.ofMinutes(10))).isEqualTo(cents);
    }

    @Test
    void aNegativeDurationIsABr10Violation() {
        assertThatThrownBy(() -> contractV1.chargeCents(Duration.ofSeconds(-1)))
                .isInstanceOfSatisfying(BusinessRuleViolation.class, violation -> assertThat(violation.rule()).isEqualTo("BR10"));
    }

    @ParameterizedTest(name = "desbloqueio {0} e minuto {1} são recusados")
    @CsvSource({"-1, 5", "100, -1"})
    void negativePricesAreBr10Violations(int unlockFeeCents, int perMinuteCents) {
        assertThatThrownBy(() -> new Fare(unlockFeeCents, perMinuteCents))
                .isInstanceOfSatisfying(BusinessRuleViolation.class, violation -> assertThat(violation.rule()).isEqualTo("BR10"));
    }
}
