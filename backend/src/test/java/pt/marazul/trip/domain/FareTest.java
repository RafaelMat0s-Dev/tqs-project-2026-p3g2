package pt.marazul.trip.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import pt.marazul.shared.domain.BusinessRuleViolation;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FareTest {
    private static final Surcharge SURCHARGE_V1 = FareFixtures.SURCHARGE_V1;
    private static final Fare CONTRACT_V1 = FareFixtures.CONTRACT_V1;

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
        assertThat(CONTRACT_V1.chargeCents(Duration.ofSeconds(seconds))).isEqualTo(cents);
    }

    @Test
    void thirtyMinutesUnderContractV1Cost250Cents() {
        assertThat(CONTRACT_V1.price(Duration.ofMinutes(30)))
                .isEqualTo(new TripCharge(30, 100, 150, 0, 0));
    }

    @ParameterizedTest(name = "uma viagem de {0} s tem {1} min de sobretaxa, {2} cêntimos, e custa {3} no total")
    @CsvSource({
            "14400, 0, 0, 1300",
            "14401, 0, 0, 1305",
            "14700, 0, 0, 1325",
            "14701, 1, 10, 1340",
            "14760, 1, 10, 1340",
            "14761, 2, 20, 1355",
            "29640, 249, 2490, 5060",
            "29700, 250, 2500, 5075",
            "29760, 251, 2500, 5080",
            "36000, 355, 2500, 5600"
    })
    void theSurchargeStartsAfterTheToleranceAndStopsAtTheCap(long seconds, long surchargeMinutes, long surchargeCents,
                                                             long totalCents) {
        TripCharge charge = CONTRACT_V1.price(Duration.ofSeconds(seconds));

        assertThat(charge.surchargeMinutes()).isEqualTo(surchargeMinutes);
        assertThat(charge.surchargeCents()).isEqualTo(surchargeCents);
        assertThat(charge.totalCents()).isEqualTo(totalCents);
    }

    @Test
    void aTenHourTripCosts56EurosWithTheSurchargeAtTheCap() {
        assertThat(CONTRACT_V1.price(Duration.ofMinutes(600)))
                .isEqualTo(new TripCharge(600, 100, 3000, 355, 2500));
    }

    @ParameterizedTest(name = "com duração máxima {0} e tolerância {1}, {2} min têm {3} min de sobretaxa")
    @CsvSource({
            "180, 5, 185, 0",
            "180, 5, 186, 1",
            "240, 0, 240, 0",
            "240, 0, 241, 1",
            "30, 0, 600, 570"
    })
    void theSurchargeLimitsComeFromTheContract(int maxDurationMinutes, int toleranceMinutes, long minutes,
                                               long surchargeMinutes) {
        Surcharge surcharge = new Surcharge(maxDurationMinutes, toleranceMinutes, 10, 1_000_000);

        assertThat(surcharge.minutes(minutes)).isEqualTo(surchargeMinutes);
        assertThat(surcharge.cents(minutes)).isEqualTo(surchargeMinutes * 10);
    }

    @ParameterizedTest(name = "com desbloqueio {0} e {1} por minuto, 10 min custam {2}")
    @CsvSource({
            "0, 7, 70",
            "150, 0, 150",
            "100, 5, 150"
    })
    void thePricesComeFromTheContract(int unlockFeeCents, int perMinuteCents, long cents) {
        assertThat(new Fare(unlockFeeCents, perMinuteCents, SURCHARGE_V1).chargeCents(Duration.ofMinutes(10)))
                .isEqualTo(cents);
    }

    @Test
    void aVeryLongTripStillHasTheSurchargeAtTheCap() {
        TripCharge charge = CONTRACT_V1.price(Duration.ofDays(3650));

        assertThat(charge.surchargeCents()).isEqualTo(2500);
        assertThat(charge.totalCents()).isPositive();
    }

    @Test
    void aNegativeDurationIsABr10Violation() {
        assertThatThrownBy(() -> CONTRACT_V1.chargeCents(Duration.ofSeconds(-1)))
                .isInstanceOfSatisfying(BusinessRuleViolation.class, violation -> assertThat(violation.rule()).isEqualTo("BR10"));
    }

    @ParameterizedTest(name = "desbloqueio {0} e minuto {1} são recusados")
    @CsvSource({"-1, 5", "100, -1"})
    void negativePricesAreBr10Violations(int unlockFeeCents, int perMinuteCents) {
        assertThatThrownBy(() -> new Fare(unlockFeeCents, perMinuteCents, SURCHARGE_V1))
                .isInstanceOfSatisfying(BusinessRuleViolation.class, violation -> assertThat(violation.rule()).isEqualTo("BR10"));
    }

    @Test
    void aFareWithoutSurchargeTermsIsRefused() {
        assertThatThrownBy(() -> new Fare(100, 5, null)).isInstanceOf(BusinessRuleViolation.class);
    }

    @ParameterizedTest(name = "sobretaxa com máximo {0}, tolerância {1}, {2} por minuto e limite {3} é recusada")
    @CsvSource({
            "-1, 5, 10, 2500",
            "240, -1, 10, 2500",
            "240, 5, -1, 2500",
            "240, 5, 10, -1"
    })
    void negativeSurchargeTermsAreBr11Violations(int maxDurationMinutes, int toleranceMinutes, int perMinuteCents,
                                                 int capCents) {
        assertThatThrownBy(() -> new Surcharge(maxDurationMinutes, toleranceMinutes, perMinuteCents, capCents))
                .isInstanceOfSatisfying(BusinessRuleViolation.class, violation -> assertThat(violation.rule()).isEqualTo("BR11"));
    }

    @Test
    void negativeStartedMinutesAreRefused() {
        assertThatThrownBy(() -> SURCHARGE_V1.minutes(-1)).isInstanceOf(BusinessRuleViolation.class);
    }

    @Test
    void aChargeWithNegativeAmountsIsRefused() {
        assertThatThrownBy(() -> new TripCharge(1, 100, 5, 0, -1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new TripCharge(1, 100, 5, -1, 0)).isInstanceOf(IllegalArgumentException.class);
    }
}
