package pt.marazul.contract.infrastructure;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import pt.marazul.contract.api.AgeRules;
import pt.marazul.contract.api.ContractFacade;
import pt.marazul.contract.application.ContractService;
import pt.marazul.contract.application.ContractVersionRepository;
import pt.marazul.contract.domain.ContractVersion;
import pt.marazul.shared.domain.BusinessRuleConflict;
import pt.marazul.support.ContractFixtures;
import pt.marazul.support.TestcontainersConfiguration;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Import({TestcontainersConfiguration.class, JdbcContractVersionRepositoryIT.FixedClock.class})
class JdbcContractVersionRepositoryIT {
    private static final Instant NOW = Instant.parse("2026-12-01T09:00:00Z");

    @TestConfiguration(proxyBeanMethods = false)
    static class FixedClock {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(NOW, ZoneOffset.UTC);
        }
    }

    @Autowired
    ContractVersionRepository repository;

    @Autowired
    ContractService service;

    @Autowired
    ContractFacade facade;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void migrationSeedsVersion1WithTheAgreedValues() {
        assertThat(repository.findAll()).first().isEqualTo(ContractFixtures.v1());
        assertThat(facade.version(1)).get().satisfies(view -> {
            assertThat(view.unlockFeeCents()).isEqualTo(100);
            assertThat(view.perMinuteCents()).isEqualTo(5);
            assertThat(view.depositCents()).isEqualTo(2500);
            assertThat(view.surchargePerMinuteCents()).isEqualTo(10);
            assertThat(view.surchargeToleranceMinutes()).isEqualTo(5);
            assertThat(view.surchargeCapCents()).isEqualTo(2500);
            assertThat(view.slaCriticalHours()).isEqualTo(4);
            assertThat(view.slaNormalHours()).isEqualTo(24);
            assertThat(view.slaPlannedHours()).isEqualTo(72);
            assertThat(view.minimumBatteryPercentage()).isEqualTo(25);
            assertThat(view.pickupWindowMinutes()).isEqualTo(15);
            assertThat(view.maxDurationMinutes()).isEqualTo(240);
            assertThat(view.maxDuration()).isEqualTo(Duration.ofMinutes(240));
            assertThat(view.minimumAge()).isEqualTo(16);
            assertThat(view.adultAge()).isEqualTo(18);
            assertThat(view.consumptionHundredthsPerKm()).isEqualTo(150);
            assertThat(view.consumptionHundredthsPerClimbMeter()).isEqualTo(6);
            assertThat(view.autonomyMarginTenthsPp()).isEqualTo(150);
        });
        assertThat(facade.ageRules()).isEqualTo(new AgeRules(16, 18));
    }

    @Test
    void theSlaColumnsUseTheBr15SeverityNames() {
        assertThat(columnNames()).contains("sla_critical_hours", "sla_normal_hours", "sla_planned_hours")
                .doesNotContain("sla_high_hours");
    }

    @Test
    void version1KeepsTheAgreedSlaHoursUnderTheNewColumns() {
        assertThat(jdbc.queryForMap("SELECT sla_critical_hours, sla_normal_hours, sla_planned_hours"
                + " FROM contract_version WHERE version = 1"))
                .containsEntry("sla_critical_hours", 4)
                .containsEntry("sla_normal_hours", 24)
                .containsEntry("sla_planned_hours", 72);
    }

    @Test
    void noConstraintKeepsAnOldSlaName() {
        assertThat(jdbc.queryForList("SELECT conname FROM pg_constraint WHERE conrelid = 'contract_version'::regclass",
                String.class)).noneMatch(name -> name.contains("sla_high_hours"))
                .contains("contract_version_sla_critical_hours_check", "contract_version_sla_normal_hours_check",
                        "contract_version_sla_planned_hours_check");
        assertThat(jdbc.queryForList("SELECT pg_get_constraintdef(oid) FROM pg_constraint"
                + " WHERE conname = 'contract_version_sla_planned_hours_check'", String.class))
                .singleElement().asString().contains("sla_planned_hours");
        assertThat(jdbc.queryForList("SELECT pg_get_constraintdef(oid) FROM pg_constraint"
                + " WHERE conname = 'contract_version_sla_normal_hours_check'", String.class))
                .singleElement().asString().contains("sla_normal_hours");
    }

    @Test
    void noIndexKeepsAnOldSlaName() {
        assertThat(jdbc.queryForList("SELECT indexdef FROM pg_indexes WHERE tablename = 'contract_version'",
                String.class)).noneMatch(definition -> definition.contains("sla_high_hours"));
    }

    private List<String> columnNames() {
        return jdbc.queryForList("SELECT column_name FROM information_schema.columns"
                + " WHERE table_name = 'contract_version'", String.class);
    }

    @Test
    void publishingANewVersionPersistsItAndLeavesVersion1Untouched() {
        ContractVersion published = service.publish(ContractFixtures.terms().perMinuteCents(7).build(), null,
                "helena@marazul.test");

        assertThat(published.number()).isEqualTo(2);
        assertThat(published.effectiveFrom()).isEqualTo(NOW);
        assertThat(published.author()).isEqualTo("helena@marazul.test");
        assertThat(published.publishedAt()).isEqualTo(NOW);
        assertThat(repository.findAll()).contains(published);
        assertThat(ContractFixtures.v1().author()).isNull();
        assertThat(facade.version(published.number())).get().extracting(view -> view.perMinuteCents()).isEqualTo(7);
        assertThat(facade.version(1)).get().extracting(view -> view.perMinuteCents()).isEqualTo(5);
        assertThat(facade.inForceAt(ContractFixtures.V1_EFFECTIVE_FROM).version()).isEqualTo(1);
        assertThat(facade.inForceAt(published.effectiveFrom()).version()).isEqualTo(published.number());
        assertThat(repository.findInForceAt(NOW)).contains(published);
        assertThat(repository.findInForceAt(NOW.minusNanos(1000))).contains(ContractFixtures.v1());
    }

    @ParameterizedTest(name = "em {0} está em vigor a versão 1")
    @CsvSource({"1970-01-01T00:00:00Z", "1970-01-01T00:00:00.000001Z", "2026-12-01T08:59:59.999999Z"})
    void findsVersion1InForceFromItsEffectiveDate(String instant) {
        assertThat(repository.findInForceAt(Instant.parse(instant))).contains(ContractFixtures.v1());
    }

    @Test
    void noVersionIsInForceJustBeforeVersion1() {
        assertThat(repository.findInForceAt(Instant.parse("1969-12-31T23:59:59.999999Z"))).isEmpty();
    }

    @Test
    void aVersionNumberCannotBePublishedTwice() {
        ContractVersion existing = repository.findAll().getFirst();

        assertThatThrownBy(() -> repository.save(new ContractVersion(existing.number(),
                Instant.parse("2046-01-01T00:00:00Z"), ContractFixtures.v1Terms())))
                .isInstanceOfSatisfying(BusinessRuleConflict.class, error -> assertThat(error.rule()).isEqualTo("BR10"));
    }

    @Test
    void publishedVersionsCannotBeUpdatedOrDeleted() {
        assertThatThrownBy(() -> jdbc.update("UPDATE contract_version SET per_minute_cents = 99 WHERE version = 1"))
                .isInstanceOf(DataAccessException.class).hasMessageContaining("imutáveis");
        assertThatThrownBy(() -> jdbc.update("DELETE FROM contract_version WHERE version = 1"))
                .isInstanceOf(DataAccessException.class).hasMessageContaining("imutáveis");
        assertThat(facade.version(1)).get().extracting(view -> view.perMinuteCents()).isEqualTo(5);
    }

    @Test
    void theDatabaseRefusesNegativeMoney() {
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO contract_version VALUES
                (999, TIMESTAMPTZ '2040-01-01 00:00:00+00', -1, 5, 2500, 10, 5, 2500, 4, 24, 72, 25, 15, 16, 18, 150, 6, 150)"""))
                .isInstanceOf(DataAccessException.class);
    }

    @ParameterizedTest(name = "idade mínima {0} e idade adulta {1} são recusadas pela base de dados")
    @CsvSource({"16, 15", "-1, 18"})
    void theDatabaseRefusesInconsistentAges(int minimumAge, int adultAge) {
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO contract_version VALUES
                (998, TIMESTAMPTZ '2040-01-01 00:00:00+00', 100, 5, 2500, 10, 5, 2500, 4, 24, 72, 25, 15, ?, ?, 150, 6, 150)""",
                minimumAge, adultAge))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void version1StoresTheAutonomyMarginInItsOwnColumn() {
        assertThat(jdbc.queryForObject(
                "SELECT autonomy_margin_tenths_pp FROM contract_version WHERE version = 1", Integer.class))
                .isEqualTo(150);
    }

    @ParameterizedTest(name = "margem de autonomia {0} é recusada pela base de dados")
    @CsvSource({"-1", "1001"})
    void theDatabaseRefusesAnAutonomyMarginOutsideZeroToOneThousand(int margin) {
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO contract_version VALUES
                (997, TIMESTAMPTZ '2040-01-01 00:00:00+00', 100, 5, 2500, 10, 5, 2500, 4, 24, 72, 25, 15, 16, 18, 150, 6, ?)""",
                margin))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
