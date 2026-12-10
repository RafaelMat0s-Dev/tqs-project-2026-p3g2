package pt.marazul.metrics.domain;

import java.math.BigDecimal;
import java.util.Optional;

public final class ServiceIndicators {
    private ServiceIndicators() {
    }

    public static BigDecimal usesPerDay(long uses, int days) {
        throw new UnsupportedOperationException();
    }

    public static Optional<BigDecimal> onTimePercent(int closed, int onTime) {
        throw new UnsupportedOperationException();
    }
}
