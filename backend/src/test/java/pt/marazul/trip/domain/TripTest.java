package pt.marazul.trip.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import pt.marazul.shared.domain.BusinessRuleConflict;
import pt.marazul.shared.domain.BusinessRuleViolation;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TripTest {
    private static final Instant STARTED = Instant.parse("2026-12-07T10:00:00Z");
    private static final Fare CONTRACT_V1 = new Fare(100, 5);

    private final Trip trip = new Trip(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), "marta", STARTED);

    @Test
    void anUnlockedTripIsInProgress() {
        assertThat(trip.isEnded()).isFalse();
        assertThat(trip.endedAt()).isNull();
        assertThat(trip.returnHubCode()).isNull();
        assertThat(trip.chargeCents()).isNull();
    }

    @Test
    void returningAtAHubAfter30MinutesEndsTheTripWithA250CentCharge() {
        Trip ended = trip.end("hotel-alvina-mar", STARTED.plus(Duration.ofMinutes(30)), CONTRACT_V1);

        assertThat(ended.isEnded()).isTrue();
        assertThat(ended.endedAt()).isEqualTo(STARTED.plus(Duration.ofMinutes(30)));
        assertThat(ended.returnHubCode()).isEqualTo("hotel-alvina-mar");
        assertThat(ended.chargeCents()).isEqualTo(250);
        assertThat(ended.duration()).isEqualTo(Duration.ofMinutes(30));
    }

    @Test
    void endingKeepsTheTripIdentity() {
        Trip ended = trip.end("hotel-alvina-mar", STARTED.plusSeconds(1801), CONTRACT_V1);

        assertThat(ended.id()).isEqualTo(trip.id());
        assertThat(ended.reservationId()).isEqualTo(trip.reservationId());
        assertThat(ended.vehicleId()).isEqualTo(trip.vehicleId());
        assertThat(ended.guestId()).isEqualTo("marta");
        assertThat(ended.startedAt()).isEqualTo(STARTED);
        assertThat(ended.chargeCents()).isEqualTo(255);
    }

    @Test
    void returningAtTheSameInstantChargesOnlyTheUnlockFee() {
        assertThat(trip.end("hotel-alvina-mar", STARTED, CONTRACT_V1).chargeCents()).isEqualTo(100);
    }

    @Test
    void aTripCannotEndBeforeItStarted() {
        assertThatThrownBy(() -> trip.end("hotel-alvina-mar", STARTED.minusSeconds(1), CONTRACT_V1))
                .isInstanceOfSatisfying(BusinessRuleViolation.class, violation -> assertThat(violation.rule()).isEqualTo(Trip.RULE));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = "   ")
    void aTripEndsAtAHub(String hubCode) {
        assertThatThrownBy(() -> trip.end(hubCode, STARTED.plusSeconds(60), CONTRACT_V1))
                .isInstanceOfSatisfying(BusinessRuleViolation.class, violation -> assertThat(violation.rule()).isEqualTo(Trip.RULE));
    }

    @Test
    void anEndedTripCannotEndAgain() {
        Trip ended = trip.end("hotel-alvina-mar", STARTED.plusSeconds(60), CONTRACT_V1);

        assertThatThrownBy(() -> ended.end("praia-da-ribeira", STARTED.plusSeconds(120), CONTRACT_V1))
                .isInstanceOfSatisfying(BusinessRuleConflict.class,
                        conflict -> assertThat(conflict.rule()).isEqualTo(Trip.ALREADY_ENDED));
    }
}
