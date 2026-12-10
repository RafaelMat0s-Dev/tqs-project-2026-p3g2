package pt.marazul.metrics.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Map;
import java.util.TreeMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class HistogramTest {
    static Histogram hist(long count, long... cumulativeForBounds) {
        double[] bounds = {0.1, 0.5, 1.0};
        Map<Double, Long> map = new TreeMap<>();
        for (int i = 0; i < cumulativeForBounds.length; i++) {
            map.put(bounds[i], cumulativeForBounds[i]);
        }
        return Histogram.of(map, count);
    }

    @Test
    @DisplayName("o histograma vazio não tem amostras nem p95")
    void emptyHasNoSamples() {
        assertThat(Histogram.empty().count()).isZero();
        assertThat(Histogram.empty().p95Millis()).isEmpty();
    }

    @ParameterizedTest(name = "{0} em 100 amostras no primeiro balde dá p95 de {1} ms")
    @CsvSource({"94, 500", "95, 100", "96, 100"})
    @DisplayName("o p95 muda do segundo para o primeiro balde nas 95 amostras")
    void p95BoundaryAtNinetyFive(long inFirstBucket, long expectedMillis) {
        assertThat(hist(100, inFirstBucket, 100, 100).p95Millis()).hasValue(expectedMillis);
    }

    @Test
    @DisplayName("uma só amostra dá o limite do balde onde caiu")
    void singleSample() {
        assertThat(hist(1, 0, 1, 1).p95Millis()).hasValue(500);
    }

    @Test
    @DisplayName("todas as amostras no primeiro balde dão o primeiro limite")
    void allInFirstBucket() {
        assertThat(hist(10, 10, 10, 10).p95Millis()).hasValue(100);
    }

    @Test
    @DisplayName("sem amostras nos limites finitos o p95 é o último limite finito")
    void noneWithinFiniteBounds() {
        // shortcut: p95 aproximado ao balde; acima do último limite devolve o último limite
        assertThat(hist(10, 0, 0, 0).p95Millis()).hasValue(1000);
    }

    @Test
    @DisplayName("os cumulativos a descer são rejeitados")
    void rejectsDecreasingCumulatives() {
        assertThatThrownBy(() -> hist(10, 5, 4, 10)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("um cumulativo acima da contagem total é rejeitado")
    void rejectsCumulativeAboveCount() {
        assertThatThrownBy(() -> hist(10, 5, 8, 11)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("somar soma contagens e cumulativos por limite")
    void plusAddsPerBound() {
        Histogram sum = hist(10, 5, 8, 10).plus(hist(4, 1, 2, 4));
        assertThat(sum).isEqualTo(hist(14, 6, 10, 14));
    }

    @Test
    @DisplayName("o histograma vazio é o elemento neutro da soma")
    void emptyIsNeutralForPlus() {
        Histogram h = hist(10, 5, 8, 10);
        assertThat(h.plus(Histogram.empty())).isEqualTo(h);
        assertThat(Histogram.empty().plus(h)).isEqualTo(h);
    }

    @Test
    @DisplayName("subtrair devolve a diferença por limite")
    void minusSubtractsPerBound() {
        assertThat(hist(14, 6, 10, 14).minus(hist(4, 1, 2, 4))).isEqualTo(hist(10, 5, 8, 10));
    }

    @Test
    @DisplayName("subtrair o vazio não altera o histograma")
    void minusEmptyIsNeutral() {
        Histogram h = hist(10, 5, 8, 10);
        assertThat(h.minus(Histogram.empty())).isEqualTo(h);
    }

    @Test
    @DisplayName("subtrair um histograma maior é rejeitado")
    void minusRejectsNegative() {
        assertThatThrownBy(() -> hist(4, 1, 2, 4).minus(hist(10, 5, 8, 10)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
