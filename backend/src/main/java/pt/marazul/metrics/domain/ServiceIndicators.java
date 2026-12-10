package pt.marazul.metrics.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Optional;

public final class ServiceIndicators {
    private ServiceIndicators() {
    }

    public static BigDecimal usesPerDay(long uses, int days) {
        if (days < 1) {
            throw new IllegalArgumentException("days must be at least 1");
        }
        return BigDecimal.valueOf(uses).divide(BigDecimal.valueOf(days), 1, RoundingMode.HALF_UP);
    }

    public static Optional<BigDecimal> onTimePercent(int closed, int onTime) {
        if (closed < 0 || onTime < 0 || onTime > closed) {
            throw new IllegalArgumentException("inconsistent ticket counts");
        }
        if (closed == 0) {
            return Optional.empty();
        }
        return Optional.of(BigDecimal.valueOf(onTime * 100L).divide(BigDecimal.valueOf(closed), 1, RoundingMode.HALF_UP));
    }
}
