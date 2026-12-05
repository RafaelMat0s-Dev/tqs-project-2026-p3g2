package pt.marazul.booking.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ReservationPeriodTest {
    private static final ZoneId LISBON = ZoneId.of("Europe/Lisbon");
    private static final LocalDate DAY = LocalDate.of(2026, 12, 10);
    private static final Duration MAXIMUM_DURATION = Duration.ofMinutes(240);

    private static Instant at(String time) {
        return DAY.atTime(LocalTime.parse(time)).atZone(LISBON).toInstant();
    }

    private final ReservationPeriod existing = ReservationPeriod.starting(at("10:00"), MAXIMUM_DURATION);

    @Test
    void endsAtTheStartPlusTheMaximumDuration() {
        assertThat(existing.startsAt()).isEqualTo(at("10:00"));
        assertThat(existing.endsAt()).isEqualTo(at("14:00"));
    }

    @ParameterizedTest(name = "candidato a partir das {0}: sobrepõe = {1}")
    @CsvSource({
            "13:59, true",
            "14:00, false",
            "06:00, false",
            "06:01, true",
            "10:00, true"
    })
    void overlapsFollowTheHalfOpenBoundaries(String candidateStart, boolean overlaps) {
        ReservationPeriod candidate = ReservationPeriod.starting(at(candidateStart), MAXIMUM_DURATION);

        assertThat(existing.overlaps(candidate)).isEqualTo(overlaps);
        assertThat(candidate.overlaps(existing)).isEqualTo(overlaps);
    }

    @ParameterizedTest(name = "em {0} a reserva já começou = {1}")
    @CsvSource({"09:59, false", "10:00, true", "10:01, true"})
    void hasStartedFromTheStartInstant(String now, boolean started) {
        assertThat(existing.hasStartedAt(at(now))).isEqualTo(started);
    }

    @ParameterizedTest(name = "duração de {0} minutos é inválida")
    @ValueSource(longs = {0, -1})
    void aNonPositiveDurationIsRejected(long minutes) {
        assertThatThrownBy(() -> ReservationPeriod.starting(at("10:00"), Duration.ofMinutes(minutes)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
