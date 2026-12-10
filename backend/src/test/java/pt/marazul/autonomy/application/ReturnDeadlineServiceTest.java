package pt.marazul.autonomy.application;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import pt.marazul.shared.domain.BusinessRuleViolation;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ReturnDeadlineServiceTest {
    private static final ZoneId LISBON = ZoneId.of("Europe/Lisbon");
    private static final LocalTime SIX_PM = LocalTime.of(18, 0);
    private static final int SPEED_KMH = 15;
    private static final String HUB = "hotel-alvina-mar";
    private static final String BEACH = "praia-da-ribeira";
    private static final String VIEWPOINT = "miradouro-costa-norte";
    private static final String VIEWPOINT_WITHOUT_SEGMENT = "mirante-sem-troco";

    private final Map<String, DestinationPort.Destination> places = Map.of(
            HUB, new DestinationPort.Destination(HUB, true),
            BEACH, new DestinationPort.Destination(BEACH, true),
            VIEWPOINT, new DestinationPort.Destination(VIEWPOINT, false),
            VIEWPOINT_WITHOUT_SEGMENT, new DestinationPort.Destination(VIEWPOINT_WITHOUT_SEGMENT, false));
    private final Map<String, Integer> meters = Map.of(
            HUB + ">" + VIEWPOINT, 6200, VIEWPOINT + ">" + HUB, 6200, HUB + ">" + BEACH, 7000);
    private final ReturnDeadlineService service = new ReturnDeadlineService(
            code -> Optional.ofNullable(places.get(code)),
            (from, to) -> Optional.ofNullable(meters.get(from + ">" + to)));

    private static Instant at(String instant) {
        return Instant.now(Clock.fixed(Instant.parse(instant), LISBON));
    }

    @ParameterizedTest(name = "Miradouro (2 × 6,2 km a 15 km/h = 50 min): desbloquear às {0} UTC é aceite = {1}")
    @CsvSource({
            "2026-12-10T17:10:00Z, true",
            "2026-12-10T17:11:00Z, false",
            "2026-12-10T17:20:00Z, false"
    })
    void theMiradouroRoundTripOfFiftyMinutesMustEndByTheDeadline(String instant, boolean accepted) {
        Instant unlockAt = at(instant);

        if (accepted) {
            assertThatCode(() -> service.requireReturnBeforeDeadline(HUB, VIEWPOINT, unlockAt, SIX_PM, SPEED_KMH, LISBON))
                    .doesNotThrowAnyException();
        } else {
            assertThatThrownBy(() -> service.requireReturnBeforeDeadline(HUB, VIEWPOINT, unlockAt, SIX_PM, SPEED_KMH,
                    LISBON))
                    .isInstanceOfSatisfying(BusinessRuleViolation.class, e -> assertThat(e.rule()).isEqualTo("BR5"));
        }
    }

    @Test
    void theDeadlineAndTheSpeedComeFromTheCaller() {
        Instant unlockAt = at("2026-12-10T18:05:00Z");

        assertThatCode(() -> service.requireReturnBeforeDeadline(HUB, VIEWPOINT, unlockAt, LocalTime.of(19, 0),
                SPEED_KMH, LISBON)).doesNotThrowAnyException();
        assertThatThrownBy(() -> service.requireReturnBeforeDeadline(HUB, VIEWPOINT, unlockAt, SIX_PM, SPEED_KMH,
                LISBON)).isInstanceOf(BusinessRuleViolation.class);
    }

    @Test
    void aFasterSpeedShortensTheRoundTrip() {
        Instant unlockAt = at("2026-12-10T17:22:00Z");

        assertThatCode(() -> service.requireReturnBeforeDeadline(HUB, VIEWPOINT, unlockAt, SIX_PM, 20, LISBON))
                .doesNotThrowAnyException();
    }

    @Test
    void aDestinationWithAHubIsNeverRefusedByTheDeadline() {
        Instant lateAtNight = at("2026-12-10T23:00:00Z");

        assertThatCode(() -> service.requireReturnBeforeDeadline(HUB, BEACH, lateAtNight, SIX_PM, SPEED_KMH, LISBON))
                .doesNotThrowAnyException();
    }

    @Test
    void anUnknownDestinationIsNotCheckedHere() {
        Instant lateAtNight = at("2026-12-10T23:00:00Z");

        assertThatCode(() -> service.requireReturnBeforeDeadline(HUB, "sitio-desconhecido", lateAtNight, SIX_PM,
                SPEED_KMH, LISBON)).doesNotThrowAnyException();
    }

    @Test
    void aPointOfInterestWithoutSegmentsCannotBeTimedAndIsNotRefused() {
        Instant lateAtNight = at("2026-12-10T23:00:00Z");

        assertThatCode(() -> service.requireReturnBeforeDeadline(HUB, VIEWPOINT_WITHOUT_SEGMENT, lateAtNight, SIX_PM,
                SPEED_KMH, LISBON)).doesNotThrowAnyException();
    }
}
