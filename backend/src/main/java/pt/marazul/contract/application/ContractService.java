package pt.marazul.contract.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import pt.marazul.contract.domain.ContractHistory;
import pt.marazul.contract.domain.ContractTerms;
import pt.marazul.contract.domain.ContractVersion;
import pt.marazul.shared.domain.BusinessRuleViolation;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

@Service
public class ContractService {
    private static final Logger log = LoggerFactory.getLogger(ContractService.class);

    private final ContractVersionRepository versions;
    private final Clock clock;
    private final ContractMetrics metrics;

    public ContractService(ContractVersionRepository versions, Clock clock, ContractMetrics metrics) {
        this.versions = versions;
        this.clock = clock;
        this.metrics = metrics;
    }

    public ContractVersion current() {
        return inForceAt(clock.instant());
    }

    public ContractVersion inForceAt(Instant instant) {
        return versions.findInForceAt(instant)
                .orElseThrow(() -> new IllegalStateException("Não há versão do contrato em vigor em " + instant + "."));
    }

    public Optional<ContractVersion> version(int number) {
        return history().byNumber(number);
    }

    public List<ContractVersion> allVersions() {
        return history().versions();
    }

    public ContractVersion publish(ContractTerms terms, Instant effectiveFrom) {
        return publish(terms, effectiveFrom, null);
    }

    public ContractVersion publish(ContractTerms terms, Instant effectiveFrom, String author) {
        Instant now = clock.instant();
        try {
            ContractVersion version = history().publish(terms,
                    effectiveFrom == null ? nextMillisecond(now) : effectiveFrom, now, author);
            versions.save(version);
            metrics.published();
            log.atInfo().setMessage("contract version published")
                    .addKeyValue("version", version.number())
                    .addKeyValue("effectiveFrom", version.effectiveFrom())
                    .addKeyValue("rule", "none")
                    .log();
            return version;
        } catch (BusinessRuleViolation violation) {
            metrics.rejected(violation.rule());
            log.atWarn().setMessage("contract publication rejected")
                    .addKeyValue("effectiveFrom", effectiveFrom)
                    .addKeyValue("rule", violation.rule())
                    .log();
            throw violation;
        }
    }

    public ContractVersion updateUsageRules(int maxDurationMinutes, int minimumAge, int adultAge, String author) {
        return updateUsageRules(maxDurationMinutes, minimumAge, adultAge, null, null, author);
    }

    public ContractVersion updateUsageRules(int maxDurationMinutes, int minimumAge, int adultAge,
                                            LocalTime returnDeadline, Integer roundTripSpeedKmh, String author) {
        Instant now = clock.instant();
        try {
            ContractHistory currentHistory = history();
            ContractTerms base = currentHistory.versions().getLast().terms();
            LocalTime resolvedDeadline = returnDeadline == null ? base.returnDeadline() : returnDeadline;
            int resolvedSpeed = roundTripSpeedKmh == null ? base.roundTripSpeedKmh() : roundTripSpeedKmh;
            ContractTerms updated = base.withUsageRules(maxDurationMinutes, minimumAge, adultAge,
                    resolvedDeadline, resolvedSpeed);
            ContractVersion version = currentHistory.publish(updated, nextMillisecond(now), now, author);
            versions.save(version);
            metrics.published();
            log.atInfo().setMessage("contract version published")
                    .addKeyValue("version", version.number())
                    .addKeyValue("effectiveFrom", version.effectiveFrom())
                    .addKeyValue("rule", "none")
                    .log();
            return version;
        } catch (BusinessRuleViolation violation) {
            metrics.rejected(violation.rule());
            log.atWarn().setMessage("contract publication rejected")
                    .addKeyValue("effectiveFrom", now)
                    .addKeyValue("rule", violation.rule())
                    .log();
            throw violation;
        }
    }

    private static Instant nextMillisecond(Instant instant) {
        Instant truncated = instant.truncatedTo(ChronoUnit.MILLIS);
        return truncated.equals(instant) ? instant : truncated.plusMillis(1);
    }

    private ContractHistory history() {
        return new ContractHistory(versions.findAll());
    }
}
