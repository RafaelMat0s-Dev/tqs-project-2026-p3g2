package pt.marazul.metrics.domain;

import java.util.Map;
import java.util.OptionalLong;
import java.util.TreeMap;
import java.util.TreeSet;

/** Cumulative counts per upper bound in seconds (Prometheus style) plus the total count. */
public record Histogram(Map<Double, Long> cumulativeByUpperBoundSeconds, long count) {
    public Histogram {
        TreeMap<Double, Long> sorted = new TreeMap<>(cumulativeByUpperBoundSeconds);
        long previous = 0;
        for (long cumulative : sorted.values()) {
            if (cumulative < previous || cumulative > count) {
                throw new IllegalArgumentException("Histograma inválido: cumulativos fora de ordem ou acima da contagem");
            }
            previous = cumulative;
        }
        cumulativeByUpperBoundSeconds = Map.copyOf(sorted);
    }

    public static Histogram empty() {
        return new Histogram(Map.of(), 0);
    }

    public static Histogram of(Map<Double, Long> cumulativeByUpperBoundSeconds, long count) {
        return new Histogram(cumulativeByUpperBoundSeconds, count);
    }

    public Histogram plus(Histogram other) {
        return combine(other, 1);
    }

    public Histogram minus(Histogram other) {
        return combine(other, -1);
    }

    private Histogram combine(Histogram other, int sign) {
        long total = count + sign * other.count;
        Map<Double, Long> result = new TreeMap<>();
        TreeSet<Double> bounds = new TreeSet<>(cumulativeByUpperBoundSeconds.keySet());
        bounds.addAll(other.cumulativeByUpperBoundSeconds.keySet());
        for (double bound : bounds) {
            long value = cumulativeByUpperBoundSeconds.getOrDefault(bound, 0L)
                    + sign * other.cumulativeByUpperBoundSeconds.getOrDefault(bound, 0L);
            if (value < 0) {
                throw new IllegalArgumentException("Histograma inválido: diferença negativa");
            }
            result.put(bound, value);
        }
        if (total < 0) {
            throw new IllegalArgumentException("Histograma inválido: diferença negativa");
        }
        return new Histogram(result, total);
    }

    public OptionalLong p95Millis() {
        if (count == 0 || cumulativeByUpperBoundSeconds.isEmpty()) {
            return OptionalLong.empty();
        }
        long rank = (95 * count + 99) / 100;
        double chosen = 0;
        for (Map.Entry<Double, Long> entry : new TreeMap<>(cumulativeByUpperBoundSeconds).entrySet()) {
            chosen = entry.getKey();
            if (entry.getValue() >= rank) {
                break;
            }
        }
        // shortcut: p95 aproximado ao limite do balde; acima do último limite finito devolve esse limite
        return OptionalLong.of(Math.round(chosen * 1000));
    }
}
