package pt.marazul.metrics.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class MetricsWindowTest {
    private static final Instant NOW = Instant.parse("2026-01-10T12:00:00Z");

    private static MinuteSample at(Instant minute, long requests) {
        return new MinuteSample(minute, requests, 0, Histogram.empty(), Histogram.empty());
    }

    @Test
    @DisplayName("a janela vazia não tem dados nem alertas")
    void emptyWindow() {
        TechnicalSummary s = new MetricsWindow().summary(NOW);
        assertThat(s.requests()).isZero();
        assertThat(s.latencyP95Millis()).isEmpty();
        assertThat(s.serverErrorTenthsPercent()).isEmpty();
        assertThat(s.telemetryDelayP95Millis()).isEmpty();
        assertThat(s.serverErrorsAboveLimit()).isFalse();
        assertThat(s.telemetryDelayAboveLimit()).isFalse();
    }

    @ParameterizedTest(name = "amostra a now{0} min conta {1} pedidos")
    @CsvSource({"-1441, 0", "-1440, 0", "-1439, 1", "-1, 1", "0, 1", "1, 0"})
    @DisplayName("só entra o minuto depois de now-24h e até now")
    void windowBoundaries(long offsetMinutes, long expected) {
        MetricsWindow window = new MetricsWindow();
        window.add(at(NOW.plus(Duration.ofMinutes(offsetMinutes)), 1));
        assertThat(window.summary(NOW).requests()).isEqualTo(expected);
    }

    @Test
    @DisplayName("duas amostras do mesmo minuto somam")
    void sameMinuteSums() {
        MetricsWindow window = new MetricsWindow();
        window.add(at(NOW.minusSeconds(120), 3));
        window.add(at(NOW.minusSeconds(120).plusSeconds(30), 4));
        assertThat(window.summary(NOW).requests()).isEqualTo(7);
    }

    @Test
    @DisplayName("2000 minutos seguidos só contam os últimos 1440")
    void memoryIsBounded() {
        MetricsWindow window = new MetricsWindow();
        for (int i = 1999; i >= 0; i--) {
            window.add(at(NOW.minus(Duration.ofMinutes(i)), 1));
        }
        assertThat(window.summary(NOW).requests()).isEqualTo(1440);
    }
}
