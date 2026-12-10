package pt.marazul.metrics.domain;

import pt.marazul.shared.domain.BusinessRuleViolation;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;

public record ReportingPeriod(LocalDate from, LocalDate to) {
    public ReportingPeriod {
        if (from == null || to == null) {
            throw new BusinessRuleViolation("PERIOD", "Indique a data inicial e a data final do período.");
        }
        if (from.isAfter(to)) {
            throw new BusinessRuleViolation("PERIOD", "A data inicial não pode ser posterior à data final.");
        }
    }

    public int days() {
        return (int) ChronoUnit.DAYS.between(from, to) + 1;
    }

    public Instant startInclusive(ZoneId zone) {
        return from.atStartOfDay(zone).toInstant();
    }

    public Instant endExclusive(ZoneId zone) {
        return to.plusDays(1).atStartOfDay(zone).toInstant();
    }
}
