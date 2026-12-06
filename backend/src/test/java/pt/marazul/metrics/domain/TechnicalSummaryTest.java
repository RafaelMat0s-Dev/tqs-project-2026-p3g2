package pt.marazul.metrics.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Instant;
import java.util.Map;
import java.util.TreeMap;

import static org.assertj.core.api.Assertions.assertThat;

class TechnicalSummaryTest {
    private static final Instant NOW = Instant.parse("2026-01-10T12:00:00Z");

    private static TechnicalSummary errors(long requests, long serverErrors) {
        MetricsWindow w = new MetricsWindow();
        w.add(new MinuteSample(NOW.minusSeconds(60), requests, serverErrors, Histogram.empty(), Histogram.empty()));
        return w.summary(NOW);
    }

    private static TechnicalSummary delay(long inFiveSeconds) {
        Map<Double, Long> map = new TreeMap<>();
        map.put(5.0, inFiveSeconds);
        map.put(6.0, 10L);
        MetricsWindow w = new MetricsWindow();
        w.add(new MinuteSample(NOW.minusSeconds(60), 10, 0, Histogram.empty(), Histogram.of(map, 10)));
        return w.summary(NOW);
    }

    @ParameterizedTest(name = "{1} erros em {0} pedidos dão {2} décimas, assinalado={3}")
    @CsvSource({
            "200, 1, 5, false",     // 0,5 %
            "400, 1, 3, false",     // 0,25 % arredonda meio para cima
            "300, 1, 3, false",     // 0,33 %
            "150, 1, 7, false",     // 0,67 %
            "100, 0, 0, false",
            "100, 1, 10, false",    // 1,0 % no limite não assinala
            "100, 2, 20, true",
            "10000, 101, 10, false",  // 1,01 % mostra 1,0 % e não assinala: a regra usa o valor exato...
            "10000, 100, 10, false",
            "10000, 102, 10, true"})  // ...serverErrors*100 > requests, logo 1,02 % assinala
    @DisplayName("a percentagem de 5xx arredonda meio para cima e assinala só acima de 1 %")
    void serverErrorPercentAndFlag(long requests, long serverErrors, long tenths, boolean flagged) {
        TechnicalSummary s = errors(requests, serverErrors);
        assertThat(s.serverErrorTenthsPercent()).hasValue(tenths);
        assertThat(s.serverErrorsAboveLimit()).isEqualTo(flagged);
    }

    @ParameterizedTest(name = "{0} amostras em 5 s de 10: p95 de {1} ms, assinalado={2}")
    @CsvSource({"10, 5000, false", "0, 6000, true"})
    @DisplayName("o atraso da telemetria só assinala acima de 5 s")
    void telemetryDelayFlag(long inFiveSeconds, long millis, boolean flagged) {
        TechnicalSummary s = delay(inFiveSeconds);
        assertThat(s.telemetryDelayP95Millis()).hasValue(millis);
        assertThat(s.telemetryDelayAboveLimit()).isEqualTo(flagged);
    }
}
