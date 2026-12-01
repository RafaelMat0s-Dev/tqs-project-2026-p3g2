package pt.marazul.identity.infrastructure;

import org.junit.jupiter.api.Test;
import pt.marazul.identity.application.StayImportService;
import pt.marazul.identity.domain.AgeCategory;
import pt.marazul.identity.domain.AgePolicy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class DemoGuestsLoaderTest {
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-01T12:00:00Z"), ZoneOffset.UTC);
    private final InMemoryGuestDirectory directory = new InMemoryGuestDirectory();
    private final HmacCodeHasher hasher = new HmacCodeHasher("test-pepper-with-at-least-32-bytes-long");
    private final DemoGuestsLoader loader = new DemoGuestsLoader(new StayImportService(directory,
            new DemoCodeGenerator(new SecureRandomCodeGenerator()), hasher, clock), clock);

    @Test
    void loadsTheDemoFamilyWithFixedCodesAndAnOpenStay() {
        loader.run(null);

        var marta = directory.findByCodeHash(hasher.hash("marta-2026")).orElseThrow();
        assertThat(marta.name()).isEqualTo("Marta");
        assertThat(directory.findByCodeHash(hasher.hash("PEDRO-2026"))).isPresent();
        assertThat(directory.findStay(marta.stayId()).orElseThrow().accessWindow(Duration.ofHours(2))
                .allowsLoginAt(clock.instant())).isTrue();
        var duarte = directory.findByCodeHash(hasher.hash("DUARTE-2026")).orElseThrow();
        var ines = directory.findByCodeHash(hasher.hash("INES-2026")).orElseThrow();
        AgePolicy policy = new AgePolicy(16, 18);
        LocalDate today = LocalDate.now(clock);
        assertThat(policy.categorize(duarte.birthDate(), today)).isEqualTo(AgeCategory.NEEDS_AUTHORIZATION);
        assertThat(policy.categorize(ines.birthDate(), today)).isEqualTo(AgeCategory.TOO_YOUNG);
        assertThat(policy.categorize(marta.birthDate(), today)).isEqualTo(AgeCategory.ADULT);
        assertThat(duarte.authorization()).isNull();
        assertThat(duarte.stayId()).isEqualTo(marta.stayId());
        assertThat(directory.findByCodeHash(hasher.hash("PEDRO-2026")).orElseThrow().stayId())
                .isNotEqualTo(marta.stayId());
    }

    @Test
    void runningAgainKeepsIdsAndAuthorizationsAndTheCodesStillWork() {
        loader.run(null);
        var duarte = directory.findByCodeHash(hasher.hash("DUARTE-2026")).orElseThrow();
        directory.save(duarte.authorizedBy(duarte.id(), clock.instant()));

        loader.run(null);

        var again = directory.findByCodeHash(hasher.hash("DUARTE-2026")).orElseThrow();
        assertThat(again.id()).isEqualTo(duarte.id());
        assertThat(again.authorization()).isNotNull();
    }

    @Test
    void afterARestartWithANewPepperTheDemoCodesStillWork() {
        loader.run(null);
        var marta = directory.findByCodeHash(hasher.hash("MARTA-2026")).orElseThrow();

        var restartedHasher = new HmacCodeHasher("");
        new DemoGuestsLoader(new StayImportService(directory,
                new DemoCodeGenerator(new SecureRandomCodeGenerator()), restartedHasher, clock), clock).run(null);

        assertThat(directory.findByCodeHash(hasher.hash("MARTA-2026"))).isEmpty();
        for (String code : new String[] {"MARTA-2026", "PEDRO-2026", "DUARTE-2026", "INES-2026"}) {
            assertThat(directory.findByCodeHash(restartedHasher.hash(code))).as(code).isPresent();
        }
        assertThat(directory.findByCodeHash(restartedHasher.hash("MARTA-2026")).orElseThrow().id())
                .isEqualTo(marta.id());
    }
}
