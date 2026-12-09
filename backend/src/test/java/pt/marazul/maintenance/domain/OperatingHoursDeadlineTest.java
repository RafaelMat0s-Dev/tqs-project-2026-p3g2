package pt.marazul.maintenance.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class OperatingHoursDeadlineTest {

    private static final ZoneId ZONE = ZoneId.of("Europe/Lisbon");

    private static Instant at(String local) {
        return LocalDateTime.parse(local).atZone(ZONE).toInstant();
    }

    @ParameterizedTest(name = "{0} + {1} h = {2}")
    @CsvSource({
            "2026-12-07T08:00, 4, 2026-12-07T12:00",
            "2026-12-07T07:59, 4, 2026-12-07T12:00",
            "2026-12-07T20:00, 4, 2026-12-08T12:00",
            "2026-12-07T16:00, 4, 2026-12-07T20:00",
            "2026-12-07T10:00, 72, 2026-12-13T10:00",
            "2027-03-27T19:00, 4, 2027-03-28T11:00"
    })
    void addsOperatingHours(String start, int hours, String expected) {
        assertThat(OperatingHoursDeadline.add(at(start), hours, ZONE)).isEqualTo(at(expected));
    }
}
