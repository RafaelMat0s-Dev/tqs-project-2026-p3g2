package pt.marazul.metrics.domain;

import pt.marazul.shared.domain.BusinessRuleViolation;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;

public record ReportingPeriod(LocalDate from, LocalDate to) {
    // Guarda técnica contra datas absurdas (overflow e 500), não é uma regra do contrato.
    static final LocalDate EARLIEST = LocalDate.of(2000, 1, 1);
    static final LocalDate LATEST = LocalDate.of(2100, 12, 31);

    public ReportingPeriod {
        if (from == null || to == null) {
            throw new BusinessRuleViolation("PERIOD", "Indique a data inicial e a data final do período.");
        }
        if (from.isBefore(EARLIEST) || to.isAfter(LATEST)) {
            throw new BusinessRuleViolation("PERIOD", "As datas do período têm de estar entre 2000-01-01 e 2100-12-31.");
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
