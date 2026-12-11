package pt.marazul.contract.application;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import pt.marazul.contract.domain.ContractVersion;
import pt.marazul.shared.domain.BusinessRuleConflict;
import pt.marazul.shared.domain.BusinessRuleViolation;
import pt.marazul.support.ContractFixtures;
import pt.marazul.support.InMemoryContractVersionRepository;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ContractServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-01T09:00:00Z");

    private final InMemoryContractVersionRepository repository = new InMemoryContractVersionRepository();
    private final ContractMetrics metrics = mock(ContractMetrics.class);
    private final ContractService service = new ContractService(repository, Clock.fixed(NOW, ZoneOffset.UTC), metrics);

    @Test
    void theSeededVersionIsInForce() {
        assertThat(service.current()).isEqualTo(ContractFixtures.v1());
    }

    @Test
    void publishingWithoutADateTakesEffectNowAndKeepsTheOldVersion() {
        ContractVersion v2 = service.publish(ContractFixtures.terms().perMinuteCents(7).build(), null);

        assertThat(v2.number()).isEqualTo(2);
        assertThat(v2.effectiveFrom()).isEqualTo(NOW);
        assertThat(service.current()).isEqualTo(v2);
        assertThat(service.version(1)).contains(ContractFixtures.v1());
        assertThat(service.inForceAt(NOW.minusSeconds(1))).isEqualTo(ContractFixtures.v1());
        assertThat(service.inForceAt(NOW)).isEqualTo(v2);
    }

    @Test
    void aFutureVersionOnlyReplacesTheCurrentOneWhenItsTimeComes() {
        Instant later = NOW.plusSeconds(3600);

        ContractVersion v2 = service.publish(ContractFixtures.terms().perMinuteCents(7).build(), later);

        assertThat(service.current().number()).isEqualTo(1);
        assertThat(service.inForceAt(later).number()).isEqualTo(v2.number());
    }

    @Test
    void anUnknownVersionIsEmpty() {
        assertThat(service.version(2)).isEmpty();
    }

    @Test
    void publishingNeedsAnEffectiveDateAfterTheLatestVersion() {
        assertThatThrownBy(() -> service.publish(ContractFixtures.v1Terms(), ContractFixtures.V1_EFFECTIVE_FROM))
                .isInstanceOfSatisfying(BusinessRuleViolation.class, error -> assertThat(error.rule()).isEqualTo("BR10"));
    }

    @ParameterizedTest(name = "com o relógio em 2026-12-01T09:00:00Z, o efeito em {0} é aceite")
    @ValueSource(strings = {"2026-12-01T09:00:00Z", "2026-12-01T09:00:00.000000001Z", "2026-12-01T09:00:01Z"})
    void anEffectiveDateFromNowOnIsAccepted(String effectiveFrom) {
        ContractVersion v2 = service.publish(ContractFixtures.v1Terms(), Instant.parse(effectiveFrom));

        assertThat(v2.number()).isEqualTo(2);
        assertThat(repository.findAll()).contains(v2);
    }

    @ParameterizedTest(name = "com o relógio em 2026-12-01T09:00:00Z, o efeito em {0} viola BR10")
    @ValueSource(strings = {"2026-12-01T08:59:59.999999999Z", "2026-12-01T08:59:59Z", "1970-01-02T00:00:00Z"})
    void anEffectiveDateInThePastIsRejectedAndNothingIsSaved(String effectiveFrom) {
        assertThatThrownBy(() -> service.publish(ContractFixtures.v1Terms(), Instant.parse(effectiveFrom)))
                .isInstanceOfSatisfying(BusinessRuleViolation.class, error -> assertThat(error.rule()).isEqualTo("BR10"));
        assertThat(repository.findAll()).containsExactly(ContractFixtures.v1());
        verify(metrics).rejected("BR10");
        verify(metrics, never()).published();
    }

    @Test
    void aPublishedVersionIsCounted() {
        service.publish(ContractFixtures.v1Terms(), NOW.plusSeconds(60));

        verify(metrics).published();
        verify(metrics, never()).rejected(anyString());
    }

    @Test
    void aConflictFromThePortIsCountedWithItsRuleAndRethrown() {
        ContractVersionRepository port = mock(ContractVersionRepository.class);
        when(port.findAll()).thenReturn(List.of(ContractFixtures.v1()));
        doThrow(new BusinessRuleConflict("BR10", "Outra publicação."))
                .when(port).save(any());

        assertThatThrownBy(() -> new ContractService(port, Clock.fixed(NOW, ZoneOffset.UTC), metrics)
                .publish(ContractFixtures.v1Terms(), NOW.plusSeconds(60)))
                .isInstanceOf(BusinessRuleConflict.class);
        verify(metrics).rejected("BR10");
        verify(metrics, never()).published();
    }

    @Test
    void publishingWithoutADateOnAClockBetweenMillisecondsTakesEffectOnTheNextMillisecond() {
        Instant between = Instant.parse("2026-12-01T09:00:00.000400Z");
        ContractService onClock = new ContractService(repository, Clock.fixed(between, ZoneOffset.UTC), metrics);

        ContractVersion v2 = onClock.publish(ContractFixtures.v1Terms(), null);

        assertThat(v2.effectiveFrom()).isEqualTo(Instant.parse("2026-12-01T09:00:00.001Z"));
    }

    @Test
    void theCurrentVersionIsAskedForTheInstantWithoutReadingEveryVersion() {
        ContractVersionRepository port = mock(ContractVersionRepository.class);
        when(port.findInForceAt(NOW)).thenReturn(Optional.of(ContractFixtures.v1()));

        assertThat(new ContractService(port, Clock.fixed(NOW, ZoneOffset.UTC), metrics).current()).isEqualTo(ContractFixtures.v1());
        verify(port, never()).findAll();
    }

    @Test
    void failsLoudlyWhenNoVersionIsInForce() {
        assertThatThrownBy(() -> service.inForceAt(Instant.parse("1969-12-31T23:59:59Z")))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void updatingUsageRulesPublishesANewVersionWithAuthorAndKeepsPricingUnchanged() {
        ContractVersion v2 = service.updateUsageRules(180, 15, 19, "helena@marazul.test");

        assertThat(v2.number()).isEqualTo(2);
        assertThat(v2.author()).isEqualTo("helena@marazul.test");
        assertThat(v2.publishedAt()).isEqualTo(NOW);
        assertThat(v2.terms().maxDurationMinutes()).isEqualTo(180);
        assertThat(v2.terms().minimumAge()).isEqualTo(15);
        assertThat(v2.terms().adultAge()).isEqualTo(19);
        assertThat(v2.terms().perMinuteCents()).isEqualTo(5);
        assertThat(service.allVersions()).containsExactly(ContractFixtures.v1(), v2);
        verify(metrics).published();
    }

    @Test
    void updatingUsageRulesCanAlsoChangeReturnDeadlineAndRoundTripSpeed() {
        ContractVersion v2 = service.updateUsageRules(240, 16, 18, LocalTime.of(19, 30), 20, "helena@marazul.test");

        assertThat(v2.terms().returnDeadline()).isEqualTo(LocalTime.of(19, 30));
        assertThat(v2.terms().roundTripSpeedKmh()).isEqualTo(20);
        verify(metrics).published();
    }

    @Test
    void invalidUsageRulesRecordRejectedMetricAndDoNotPublish() {
        assertThatThrownBy(() -> service.updateUsageRules(500, 16, 18, "helena@marazul.test"))
                .isInstanceOfSatisfying(BusinessRuleViolation.class, error -> assertThat(error.rule()).isEqualTo("BR11"));
        assertThat(service.allVersions()).containsExactly(ContractFixtures.v1());
        verify(metrics).rejected("BR11");
        verify(metrics, never()).published();
    }
}
