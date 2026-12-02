package pt.marazul.trip.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;

class PickupWindowTest {
    private final PickupWindow window = new PickupWindow(Instant.parse("2026-12-01T15:02:00Z"), Duration.ofMinutes(15));

    @ParameterizedTest(name = "desbloquear às {0} é aceite: {1}")
    @CsvSource({
            "2026-12-01T15:01:59Z, false",
            "2026-12-01T15:02:00Z, true",
            "2026-12-01T15:16:59Z, true",
            "2026-12-01T15:17:00Z, true",
            "2026-12-01T15:17:01Z, false"
    })
    void unlockIsAllowedUntilTheEndOfTheWindowInclusive(Instant instant, boolean allowed) {
        assertThat(window.allowsUnlockAt(instant)).isEqualTo(allowed);
    }

    @ParameterizedTest
    @CsvSource({"15, 2026-12-01T15:17:00Z", "10, 2026-12-01T15:12:00Z"})
    void theWindowLengthComesFromTheContract(long minutes, Instant closesAt) {
        assertThat(new PickupWindow(Instant.parse("2026-12-01T15:02:00Z"), Duration.ofMinutes(minutes)).closesAt()).isEqualTo(closesAt);
    }

    @Test
    void aClosedWindowIsABr6Violation() {
        assertThat(window.closed().rule()).isEqualTo("BR6");
    }

    @ParameterizedTest(name = "às {0} a janela ainda não abriu: {1}")
    @CsvSource({
            "2026-12-01T15:01:59Z, true",
            "2026-12-01T15:02:00Z, false",
            "2026-12-01T15:17:01Z, false"
    })
    void theWindowIsNotYetOpenOnlyBeforeTheReservationStart(Instant instant, boolean notYetOpen) {
        assertThat(window.isNotYetOpenAt(instant)).isEqualTo(notYetOpen);
    }

    @Test
    void theWindowOpensWhenTheReservationStarts() {
        assertThat(window.opensAt()).isEqualTo(Instant.parse("2026-12-01T15:02:00Z"));
    }

    @ParameterizedTest
    @CsvSource({
            "2026-12-01T15:02:00Z, Europe/Lisbon, 01/12 às 15:02",
            "2026-07-01T14:02:00Z, Europe/Lisbon, 01/07 às 15:02",
            "2026-12-31T23:30:00Z, Europe/Lisbon, 31/12 às 23:30",
            "2026-12-31T23:30:00Z, Asia/Tokyo, 01/01 às 08:30"
    })
    void anEarlyAttemptIsABr6ViolationThatSaysWhenTheWindowOpensInTheGivenZone(
            Instant start, String zone, String opening) {
        TripRuleViolation violation = new PickupWindow(start, Duration.ofMinutes(15)).notYetOpen(ZoneId.of(zone));

        assertThat(violation.rule()).isEqualTo("BR6");
        assertThat(violation.getMessage())
                .isEqualTo("A janela de levantamento abre a " + opening + ". Tente novamente a essa hora.");
    }

    @Test
    void aClosedWindowSaysTheReservationExpiredAfterTheWindowLength() {
        assertThat(window.closed().getMessage())
                .isEqualTo("A sua reserva expirou porque passaram mais de 15 minutos. Faça uma nova reserva.");
        assertThat(new PickupWindow(window.reservationStart(), Duration.ofMinutes(10)).closed().getMessage())
                .isEqualTo("A sua reserva expirou porque passaram mais de 10 minutos. Faça uma nova reserva.");
    }
}
