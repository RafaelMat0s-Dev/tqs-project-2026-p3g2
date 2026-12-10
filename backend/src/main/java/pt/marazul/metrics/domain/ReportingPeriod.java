package pt.marazul.metrics.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

public record ReportingPeriod(LocalDate from, LocalDate to) {
    public int days() {
        throw new UnsupportedOperationException();
    }

    public Instant startInclusive(ZoneId zone) {
        throw new UnsupportedOperationException();
    }

    public Instant endExclusive(ZoneId zone) {
        throw new UnsupportedOperationException();
    }
}
