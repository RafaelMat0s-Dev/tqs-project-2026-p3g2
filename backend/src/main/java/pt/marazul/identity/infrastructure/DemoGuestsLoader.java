package pt.marazul.identity.infrastructure;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import pt.marazul.identity.application.ImportStays;
import pt.marazul.identity.domain.OccupantDraft;
import pt.marazul.identity.domain.StayDraft;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@Component
@Profile("demo")
public class DemoGuestsLoader implements ApplicationRunner {
    private final ImportStays importStays;
    private final Clock clock;

    public DemoGuestsLoader(ImportStays importStays, Clock clock) {
        this.importStays = importStays;
        this.clock = clock;
    }

    @Override
    public void run(ApplicationArguments args) {
        LocalDate today = LocalDate.now(clock);
        var checkIn = today.minusDays(1).atTime(LocalTime.of(15, 0)).atZone(clock.getZone()).toInstant();
        var checkOut = today.plusDays(5).atTime(LocalTime.of(11, 0)).atZone(clock.getZone()).toInstant();
        importStays.importStays(List.of(
                new StayDraft("DEMO-0001", checkIn, checkOut, List.of(
                        occupant("marta", "Marta", today.minusYears(35)),
                        occupant("duarte", "Duarte", today.minusYears(16).minusMonths(1)),
                        occupant("ines", "Inês", today.minusYears(12)))),
                new StayDraft("DEMO-0002", checkIn, checkOut, List.of(
                        occupant("pedro", "Pedro", today.minusYears(40))))));
    }

    private static OccupantDraft occupant(String ref, String name, LocalDate birthDate) {
        return new OccupantDraft(ref, name, birthDate, false);
    }
}
