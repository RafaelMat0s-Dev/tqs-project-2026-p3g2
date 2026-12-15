package pt.marazul.trip.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import pt.marazul.shared.domain.BusinessRuleViolation;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TripReturnTest {
    private static final UUID TRIP = UUID.randomUUID();
    private static final Instant STARTED = Instant.parse("2026-12-07T10:00:00Z");
    private static final Fare CONTRACT_V1 = FareFixtures.CONTRACT_V1;

    @Test
    void returningAtAHubAfter30MinutesCosts250Cents() {
        TripReturn tripReturn = TripReturn.of(TRIP, STARTED, "hotel-alvina-mar", STARTED.plus(Duration.ofMinutes(30)), 1, CONTRACT_V1);

        assertThat(tripReturn.tripId()).isEqualTo(TRIP);
        assertThat(tripReturn.hubCode()).isEqualTo("hotel-alvina-mar");
        assertThat(tripReturn.startedAt()).isEqualTo(STARTED);
        assertThat(tripReturn.endedAt()).isEqualTo(STARTED.plus(Duration.ofMinutes(30)));
        assertThat(tripReturn.duration()).isEqualTo(Duration.ofMinutes(30));
        assertThat(tripReturn.chargeCents()).isEqualTo(250);
    }

    @Test
    void oneSecondMoreStartsAnotherMinute() {
        assertThat(TripReturn.of(TRIP, STARTED, "hotel-alvina-mar", STARTED.plusSeconds(1801), 1, CONTRACT_V1).chargeCents())
                .isEqualTo(255);
    }

    @Test
    void returningAtTheUnlockInstantChargesOnlyTheUnlockFee() {
        assertThat(TripReturn.of(TRIP, STARTED, "hotel-alvina-mar", STARTED, 1, CONTRACT_V1).chargeCents()).isEqualTo(100);
    }

    @Test
    void aTripCannotEndBeforeItStarted() {
        assertThatThrownBy(() -> TripReturn.of(TRIP, STARTED, "hotel-alvina-mar", STARTED.minusSeconds(1), 1, CONTRACT_V1))
                .isInstanceOfSatisfying(BusinessRuleViolation.class,
                        violation -> assertThat(violation.rule()).isEqualTo(TripReturn.RULE));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = "   ")
    void aTripEndsAtAHub(String hubCode) {
        assertThatThrownBy(() -> TripReturn.of(TRIP, STARTED, hubCode, STARTED.plusSeconds(60), 1, CONTRACT_V1))
                .isInstanceOfSatisfying(BusinessRuleViolation.class,
                        violation -> assertThat(violation.rule()).isEqualTo(TripReturn.RULE));
    }

    @ParameterizedTest
    @CsvSource({
            "0, 100",
            "1800, 250",
            "1801, 255",
            "36000, 5600"
    })
    void aForcedCloseChargesUntilTheInstantOfTheClose(long seconds, long expectedCents) {
        TripReturn closed = TripReturn.forcedClose(TRIP, STARTED, STARTED.plusSeconds(seconds), 1, CONTRACT_V1);

        assertThat(closed.tripId()).isEqualTo(TRIP);
        assertThat(closed.endedAt()).isEqualTo(STARTED.plusSeconds(seconds));
        assertThat(closed.chargeCents()).isEqualTo(expectedCents);
    }

    @Test
    void aForcedCloseHasNoReturnHub() {
        TripReturn closed = TripReturn.forcedClose(TRIP, STARTED, STARTED.plus(Duration.ofHours(10)), 1, CONTRACT_V1);

        assertThat(closed.hubCode()).isNull();
        assertThat(closed.forced()).isTrue();
    }

    @Test
    void aReturnAtAHubIsNotForced() {
        assertThat(TripReturn.of(TRIP, STARTED, "hotel-alvina-mar", STARTED.plusSeconds(60), 1, CONTRACT_V1).forced())
                .isFalse();
    }

    @Test
    void aForcedCloseCannotEndBeforeTheTripStarted() {
        assertThatThrownBy(() -> TripReturn.forcedClose(TRIP, STARTED, STARTED.minusSeconds(1), 1, CONTRACT_V1))
                .isInstanceOfSatisfying(BusinessRuleViolation.class,
                        violation -> assertThat(violation.rule()).isEqualTo(TripReturn.RULE));
    }

    @Test
    void theDurationCountsWholeSecondsOnTheClockShownToTheGuest() {
        Instant started = Instant.parse("2026-12-07T10:00:00.100Z");

        TripReturn atThirtyMinutes = TripReturn.of(TRIP, started, "hotel-alvina-mar",
                Instant.parse("2026-12-07T10:30:00.900Z"), 1, CONTRACT_V1);
        TripReturn oneSecondLater = TripReturn.of(TRIP, started, "hotel-alvina-mar",
                Instant.parse("2026-12-07T10:30:01.000Z"), 1, CONTRACT_V1);

        assertThat(atThirtyMinutes.duration()).isEqualTo(Duration.ofMinutes(30));
        assertThat(atThirtyMinutes.chargeCents()).isEqualTo(250);
        assertThat(oneSecondLater.chargeCents()).isEqualTo(255);
    }
}
