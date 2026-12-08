package pt.marazul.metrics.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MinuteSampleTest {
    private static MinuteSample sample(Instant minute, long requests, long errors) {
        return new MinuteSample(minute, requests, errors, Histogram.empty(), Histogram.empty());
    }

    @Test
    @DisplayName("o minuto é truncado ao minuto")
    void minuteIsTruncated() {
        assertThat(sample(Instant.parse("2026-01-10T12:00:59.999Z"), 1, 0).minute())
                .isEqualTo(Instant.parse("2026-01-10T12:00:00Z"));
    }

    @ParameterizedTest(name = "{0} pedidos com {1} erros 5xx é rejeitado")
    @CsvSource({"-1, 0", "1, -1", "5, 6"})
    @DisplayName("contagens negativas ou mais erros do que pedidos são rejeitados")
    void rejectsInvalidCounts(long requests, long errors) {
        Instant minute = Instant.parse("2026-01-10T12:00:00Z");
        assertThatThrownBy(() -> sample(minute, requests, errors)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("tantos erros quanto pedidos é aceite")
    void allErrorsAccepted() {
        assertThat(sample(Instant.parse("2026-01-10T12:00:00Z"), 5, 5).serverErrors()).isEqualTo(5);
    }
}
