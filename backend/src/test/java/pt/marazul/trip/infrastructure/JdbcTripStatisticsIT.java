package pt.marazul.trip.infrastructure;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import pt.marazul.support.TestcontainersConfiguration;
import pt.marazul.trip.api.TripStatistics;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class JdbcTripStatisticsIT {
    // Períodos próprios (2020), longe dos dados dos outros testes
    private static final Instant FROM = Instant.parse("2020-03-01T00:00:00Z");
    private static final Instant TO = Instant.parse("2020-04-01T00:00:00Z");
    private static final String GUEST = "jdbc-statistics-it";

    @Autowired
    JdbcTemplate jdbc;

    private TripStatistics statistics;

    @BeforeEach
    void setUp() {
        statistics = new JdbcTripStatistics(jdbc);
    }

    @AfterEach
    void cleanUp() {
        jdbc.update("DELETE FROM trip_trip WHERE guest_id = ?", GUEST);
    }

    private void tripStartedAt(String instant) {
        jdbc.update("""
                INSERT INTO trip_trip (id, reservation_id, vehicle_id, vehicle_code, guest_id, started_at, origin_hub_code)
                VALUES (?, ?, ?, 'B-17', ?, ?::timestamptz, 'Hotel Alvina Mar')""",
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), GUEST, instant);
    }

    @Test
    void noTripsInThePeriodGiveZero() {
        assertThat(statistics.startedBetween(FROM, TO)).isZero();
    }

    @Test
    void onlyTripsStartedInsideThePeriodAreCounted() {
        tripStartedAt("2020-03-10T12:00:00Z");
        tripStartedAt("2020-03-20T08:30:00Z");
        tripStartedAt("2020-02-28T23:59:59Z");
        tripStartedAt("2020-05-01T00:00:00Z");

        assertThat(statistics.startedBetween(FROM, TO)).isEqualTo(2);
    }

    @Test
    void aTripStartedExactlyAtTheStartIsCounted() {
        tripStartedAt("2020-03-01T00:00:00Z");

        assertThat(statistics.startedBetween(FROM, TO)).isEqualTo(1);
    }

    @Test
    void aTripStartedExactlyAtTheEndIsNotCounted() {
        tripStartedAt("2020-04-01T00:00:00Z");

        assertThat(statistics.startedBetween(FROM, TO)).isZero();
    }
}
