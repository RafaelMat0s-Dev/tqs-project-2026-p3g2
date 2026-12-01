package pt.marazul.identity.domain;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class GuestAccessWindowTest {
    private final GuestAccessWindow window = new GuestAccessWindow(
            Instant.parse("2026-11-24T15:00:00Z"), Instant.parse("2026-12-01T11:00:00Z"), Duration.ofHours(2));

    @ParameterizedTest
    @CsvSource({
            "2026-12-01T13:00:00Z, true",
            "2026-12-01T13:00:01Z, false",
            "2026-12-01T13:01:00Z, false",
            "2026-11-24T14:59:59Z, false",
            "2026-11-24T15:00:00Z, true"
    })
    void loginIsAllowedFromCheckInUntilTwoHoursAfterCheckOut(String at, boolean expected) {
        assertThat(window.allowsLoginAt(Instant.parse(at))).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({
            "2026-12-01T12:50:00Z, 2026-12-01T13:00:00Z",
            "2026-11-30T09:00:00Z, 2026-11-30T17:00:00Z"
    })
    void sessionEndsAtTheEarlierOfMaxSessionAndWindowClose(String loginAt, String expected) {
        assertThat(window.sessionExpiry(Instant.parse(loginAt), Duration.ofHours(8))).isEqualTo(Instant.parse(expected));
    }

    @ParameterizedTest
    @CsvSource({
            "2026-12-01T13:59:59Z, true",
            "2026-12-01T14:00:00Z, true",
            "2026-12-01T14:00:01Z, false"
    })
    void theGraceComesFromTheConfiguredValue(String at, boolean expected) {
        GuestAccessWindow threeHours = new GuestAccessWindow(window.checkIn(), window.checkOut(), Duration.ofHours(3));

        assertThat(threeHours.allowsLoginAt(Instant.parse(at))).isEqualTo(expected);
        assertThat(threeHours.closesAt()).isEqualTo(Instant.parse("2026-12-01T14:00:00Z"));
    }

    @ParameterizedTest
    @CsvSource({
            "PT2H, 2 horas",
            "PT1H, 1 hora",
            "PT90M, 90 minutos",
            "PT1M, 1 minuto"
    })
    void closedMessageStatesTheConfiguredGrace(String grace, String expected) {
        GuestAccessWindow configured = new GuestAccessWindow(window.checkIn(), window.checkOut(), Duration.parse(grace));

        assertThat(configured.closed().getMessage())
                .isEqualTo("Este código não é válido neste momento. Vale do check-in até " + expected
                        + " depois do check-out.");
    }

    @Test
    void closedIsBr13() {
        assertThat(window.closed().rule()).isEqualTo("BR13");
    }

    @Test
    void stayExposesItsWindow() {
        Stay stay = new Stay(java.util.UUID.randomUUID(), "ref", window.checkIn(), window.checkOut());
        assertThat(stay.accessWindow(Duration.ofHours(2))).isEqualTo(window);
    }
}
