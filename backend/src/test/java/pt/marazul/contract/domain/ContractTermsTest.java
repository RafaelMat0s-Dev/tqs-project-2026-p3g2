package pt.marazul.contract.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import pt.marazul.shared.domain.BusinessRuleViolation;
import pt.marazul.support.ContractFixtures;
import pt.marazul.support.ContractFixtures.Builder;

import java.time.Duration;
import java.time.LocalTime;
import java.util.function.Consumer;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ContractTermsTest {
    @Test
    void v1HoldsTheAgreedValues() {
        ContractTerms terms = ContractFixtures.v1Terms();

        assertThat(terms.unlockFeeCents()).isEqualTo(100);
        assertThat(terms.perMinuteCents()).isEqualTo(5);
        assertThat(terms.depositCents()).isEqualTo(2500);
        assertThat(terms.surchargePerMinuteCents()).isEqualTo(10);
        assertThat(terms.surchargeToleranceMinutes()).isEqualTo(5);
        assertThat(terms.surchargeCapCents()).isEqualTo(2500);
        assertThat(terms.slaCriticalHours()).isEqualTo(4);
        assertThat(terms.slaNormalHours()).isEqualTo(24);
        assertThat(terms.slaPlannedHours()).isEqualTo(72);
        assertThat(terms.minimumBatteryPercentage()).isEqualTo(25);
        assertThat(terms.pickupWindow()).isEqualTo(Duration.ofMinutes(15));
        assertThat(terms.maxDurationMinutes()).isEqualTo(240);
        assertThat(terms.minimumAge()).isEqualTo(16);
        assertThat(terms.adultAge()).isEqualTo(18);
        assertThat(terms.consumptionHundredthsPerKm()).isEqualTo(150);
        assertThat(terms.consumptionHundredthsPerClimbMeter()).isEqualTo(6);
        assertThat(terms.autonomyMarginTenthsPp()).isEqualTo(150);
        assertThat(terms.returnDeadline()).isEqualTo(LocalTime.of(18, 0));
        assertThat(terms.roundTripSpeedKmh()).isEqualTo(15);
    }

    @Test
    void withUsageRulesUpdatesOnlyUsageRules() {
        ContractTerms updated = ContractFixtures.v1Terms().withUsageRules(180, 14, 18);

        assertThat(updated.maxDurationMinutes()).isEqualTo(180);
        assertThat(updated.minimumAge()).isEqualTo(14);
        assertThat(updated.adultAge()).isEqualTo(18);
        assertThat(updated.returnDeadline()).isEqualTo(LocalTime.of(18, 0));
        assertThat(updated.roundTripSpeedKmh()).isEqualTo(15);
        assertThat(updated.unlockFeeCents()).isEqualTo(100);
        assertThat(updated.depositCents()).isEqualTo(2500);

        ContractTerms withDeadlineAndSpeed = ContractFixtures.v1Terms()
                .withUsageRules(180, 14, 18, LocalTime.of(19, 0), 20);
        assertThat(withDeadlineAndSpeed.returnDeadline()).isEqualTo(LocalTime.of(19, 0));
        assertThat(withDeadlineAndSpeed.roundTripSpeedKmh()).isEqualTo(20);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("validBoundaries")
    void acceptsTheBoundaryValue(String description, Consumer<Builder> change) {
        Builder builder = ContractFixtures.terms();
        change.accept(builder);

        assertThatCode(builder::build).doesNotThrowAnyException();
    }

    static Stream<Arguments> validBoundaries() {
        return Stream.of(
                Arguments.of("desbloqueio 0 cêntimos", (Consumer<Builder>) b -> b.unlockFeeCents(0)),
                Arguments.of("minuto 0 cêntimos", (Consumer<Builder>) b -> b.perMinuteCents(0)),
                Arguments.of("caução 0 cêntimos", (Consumer<Builder>) b -> b.depositCents(0)),
                Arguments.of("sobretaxa por minuto 0 cêntimos", (Consumer<Builder>) b -> b.surchargePerMinuteCents(0)),
                Arguments.of("tolerância 0 minutos", (Consumer<Builder>) b -> b.surchargeToleranceMinutes(0)),
                Arguments.of("limite da sobretaxa 0 cêntimos", (Consumer<Builder>) b -> b.surchargeCapCents(0)),
                Arguments.of("prazo crítico 1 hora", (Consumer<Builder>) b -> b.slaCriticalHours(1)),
                Arguments.of("prazo normal 1 hora", (Consumer<Builder>) b -> b.slaNormalHours(1)),
                Arguments.of("prazo planeado 1 hora", (Consumer<Builder>) b -> b.slaPlannedHours(1)),
                Arguments.of("bateria mínima 0 %", (Consumer<Builder>) b -> b.minimumBatteryPercentage(0)),
                Arguments.of("bateria mínima 100 %", (Consumer<Builder>) b -> b.minimumBatteryPercentage(100)),
                Arguments.of("janela de levantamento 1 minuto", (Consumer<Builder>) b -> b.pickupWindowMinutes(1)),
                Arguments.of("duração máxima 30 minutos", (Consumer<Builder>) b -> b.maxDurationMinutes(30)),
                Arguments.of("duração máxima 240 minutos", (Consumer<Builder>) b -> b.maxDurationMinutes(240)),
                Arguments.of("duração máxima 480 minutos", (Consumer<Builder>) b -> b.maxDurationMinutes(480)),
                Arguments.of("idade mínima 0 anos", (Consumer<Builder>) b -> b.minimumAge(0)),
                Arguments.of("idade adulta igual à mínima (16 e 16)", (Consumer<Builder>) b -> b.minimumAge(16).adultAge(16)),
                Arguments.of("idade adulta um ano acima da mínima (16 e 17)", (Consumer<Builder>) b -> b.minimumAge(16).adultAge(17)),
                Arguments.of("consumo por km 0", (Consumer<Builder>) b -> b.consumptionHundredthsPerKm(0)),
                Arguments.of("consumo por metro de subida 0", (Consumer<Builder>) b -> b.consumptionHundredthsPerClimbMeter(0)),
                Arguments.of("margem de autonomia 0", (Consumer<Builder>) b -> b.autonomyMarginTenthsPp(0)),
                Arguments.of("margem de autonomia 150 (15 pp)", (Consumer<Builder>) b -> b.autonomyMarginTenthsPp(150)),
                Arguments.of("margem de autonomia 1000 (100 pp)", (Consumer<Builder>) b -> b.autonomyMarginTenthsPp(1000)),
                Arguments.of("hora-limite 00:00", (Consumer<Builder>) b -> b.returnDeadline(LocalTime.MIDNIGHT)),
                Arguments.of("hora-limite 19:00", (Consumer<Builder>) b -> b.returnDeadline(LocalTime.of(19, 0))),
                Arguments.of("hora-limite 23:59", (Consumer<Builder>) b -> b.returnDeadline(LocalTime.of(23, 59))),
                Arguments.of("velocidade de ida e volta 1 km/h", (Consumer<Builder>) b -> b.roundTripSpeedKmh(1)),
                Arguments.of("velocidade de ida e volta 100 km/h", (Consumer<Builder>) b -> b.roundTripSpeedKmh(100)));
    }

    @ParameterizedTest(name = "{0} viola {2}")
    @MethodSource("invalidValues")
    void rejectsTheValueJustOutsideTheBoundary(String description, Consumer<Builder> change, String rule) {
        Builder builder = ContractFixtures.terms();
        change.accept(builder);

        assertThatThrownBy(builder::build)
                .isInstanceOfSatisfying(BusinessRuleViolation.class, error -> assertThat(error.rule()).isEqualTo(rule));
    }

    static Stream<Arguments> invalidValues() {
        return Stream.of(
                Arguments.of("desbloqueio -1 cêntimo", (Consumer<Builder>) b -> b.unlockFeeCents(-1), "BR10"),
                Arguments.of("minuto -1 cêntimo", (Consumer<Builder>) b -> b.perMinuteCents(-1), "BR10"),
                Arguments.of("caução -1 cêntimo", (Consumer<Builder>) b -> b.depositCents(-1), "BR9"),
                Arguments.of("sobretaxa por minuto -1 cêntimo", (Consumer<Builder>) b -> b.surchargePerMinuteCents(-1), "BR11"),
                Arguments.of("tolerância -1 minuto", (Consumer<Builder>) b -> b.surchargeToleranceMinutes(-1), "BR11"),
                Arguments.of("limite da sobretaxa -1 cêntimo", (Consumer<Builder>) b -> b.surchargeCapCents(-1), "BR11"),
                Arguments.of("prazo crítico 0 horas", (Consumer<Builder>) b -> b.slaCriticalHours(0), "BR15"),
                Arguments.of("prazo normal 0 horas", (Consumer<Builder>) b -> b.slaNormalHours(0), "BR15"),
                Arguments.of("prazo planeado 0 horas", (Consumer<Builder>) b -> b.slaPlannedHours(0), "BR15"),
                Arguments.of("bateria mínima -1 %", (Consumer<Builder>) b -> b.minimumBatteryPercentage(-1), "BR1"),
                Arguments.of("bateria mínima 101 %", (Consumer<Builder>) b -> b.minimumBatteryPercentage(101), "BR1"),
                Arguments.of("janela de levantamento 0 minutos", (Consumer<Builder>) b -> b.pickupWindowMinutes(0), "BR6"),
                Arguments.of("duração máxima 29 minutos", (Consumer<Builder>) b -> b.maxDurationMinutes(29), "BR11"),
                Arguments.of("duração máxima 481 minutos", (Consumer<Builder>) b -> b.maxDurationMinutes(481), "BR11"),
                Arguments.of("duração máxima 500 minutos", (Consumer<Builder>) b -> b.maxDurationMinutes(500), "BR11"),
                Arguments.of("idade mínima -1 anos", (Consumer<Builder>) b -> b.minimumAge(-1).adultAge(18), "BR14"),
                Arguments.of("idade adulta um ano abaixo da mínima (16 e 15)", (Consumer<Builder>) b -> b.minimumAge(16).adultAge(15), "BR14"),
                Arguments.of("consumo por km -1", (Consumer<Builder>) b -> b.consumptionHundredthsPerKm(-1), "BR2"),
                Arguments.of("consumo por metro de subida -1", (Consumer<Builder>) b -> b.consumptionHundredthsPerClimbMeter(-1), "BR2"),
                Arguments.of("margem de autonomia -1", (Consumer<Builder>) b -> b.autonomyMarginTenthsPp(-1), "BR3"),
                Arguments.of("margem de autonomia 1001", (Consumer<Builder>) b -> b.autonomyMarginTenthsPp(1001), "BR3"),
                Arguments.of("sem hora-limite", (Consumer<Builder>) b -> b.returnDeadline(null), "BR5"),
                Arguments.of("velocidade de ida e volta 0 km/h", (Consumer<Builder>) b -> b.roundTripSpeedKmh(0), "BR5"),
                Arguments.of("velocidade de ida e volta 101 km/h", (Consumer<Builder>) b -> b.roundTripSpeedKmh(101), "BR5"));
    }
}
