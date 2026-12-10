package pt.marazul.metrics.infrastructure;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class TripStatisticsAdapterTest {
    @Test
    void delegatesToTheTripModuleWithTheSameInstants() {
        Instant from = Instant.parse("2026-01-01T00:00:00Z");
        Instant to = Instant.parse("2026-02-01T00:00:00Z");
        TripStatisticsAdapter adapter = new TripStatisticsAdapter(
                (f, t) -> f.equals(from) && t.equals(to) ? 1271 : -1);

        assertThat(adapter.startedBetween(from, to)).isEqualTo(1271);
    }
}
