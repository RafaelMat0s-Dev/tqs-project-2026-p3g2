package pt.marazul.contract.domain;

import pt.marazul.shared.domain.BusinessRuleViolation;

import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

public final class ContractHistory {
    private static final DateTimeFormatter HOUR_FORMAT = DateTimeFormatter.ofPattern("HH:mm");
    private static final List<TermField> FIELDS = List.of(
            new TermField("unlockFeeCents", t -> Integer.toString(t.unlockFeeCents())),
            new TermField("perMinuteCents", t -> Integer.toString(t.perMinuteCents())),
            new TermField("depositCents", t -> Integer.toString(t.depositCents())),
            new TermField("surchargePerMinuteCents", t -> Integer.toString(t.surchargePerMinuteCents())),
            new TermField("surchargeToleranceMinutes", t -> Integer.toString(t.surchargeToleranceMinutes())),
            new TermField("surchargeCapCents", t -> Integer.toString(t.surchargeCapCents())),
            new TermField("slaCriticalHours", t -> Integer.toString(t.slaCriticalHours())),
            new TermField("slaNormalHours", t -> Integer.toString(t.slaNormalHours())),
            new TermField("slaPlannedHours", t -> Integer.toString(t.slaPlannedHours())),
            new TermField("minimumBatteryPercentage", t -> Integer.toString(t.minimumBatteryPercentage())),
            new TermField("pickupWindowMinutes", t -> Integer.toString(t.pickupWindowMinutes())),
            new TermField("maxDurationMinutes", t -> Integer.toString(t.maxDurationMinutes())),
            new TermField("minimumAge", t -> Integer.toString(t.minimumAge())),
            new TermField("adultAge", t -> Integer.toString(t.adultAge())),
            new TermField("consumptionHundredthsPerKm", t -> Integer.toString(t.consumptionHundredthsPerKm())),
            new TermField("consumptionHundredthsPerClimbMeter",
                    t -> Integer.toString(t.consumptionHundredthsPerClimbMeter())),
            new TermField("autonomyMarginTenthsPp", t -> Integer.toString(t.autonomyMarginTenthsPp())),
            new TermField("returnDeadline", t -> HOUR_FORMAT.format(t.returnDeadline())),
            new TermField("roundTripSpeedKmh", t -> Integer.toString(t.roundTripSpeedKmh())));

    private final List<ContractVersion> versions;

    public ContractHistory(List<ContractVersion> versions) {
        List<ContractVersion> sorted = versions.stream().sorted(Comparator.comparingInt(ContractVersion::number)).toList();
        for (int index = 0; index < sorted.size(); index++) {
            if (sorted.get(index).number() != index + 1) {
                throw new IllegalArgumentException("As versões do contrato têm de ser numeradas sem falhas a partir de 1.");
            }
            if (index > 0 && !sorted.get(index).effectiveFrom().isAfter(sorted.get(index - 1).effectiveFrom())) {
                throw new IllegalArgumentException("As datas de entrada em vigor têm de ser crescentes.");
            }
        }
        this.versions = sorted;
    }

    public List<ContractVersion> versions() {
        return versions;
    }

    public Optional<ContractVersion> inForceAt(Instant instant) {
        return versions.stream().filter(version -> !version.effectiveFrom().isAfter(instant))
                .reduce((earlier, later) -> later);
    }

    public Optional<ContractVersion> byNumber(int number) {
        return versions.stream().filter(version -> version.number() == number).findFirst();
    }

    public ContractVersion publish(ContractTerms terms, Instant effectiveFrom, Instant publishedAt) {
        return publish(terms, effectiveFrom, publishedAt, null);
    }

    public ContractVersion publish(ContractTerms terms, Instant effectiveFrom, Instant publishedAt, String author) {
        if (effectiveFrom.isBefore(publishedAt)) {
            throw new BusinessRuleViolation("BR10",
                    "A nova versão do contrato não pode entrar em vigor no passado, antes de " + publishedAt + ".");
        }
        if (!versions.isEmpty() && !effectiveFrom.isAfter(versions.getLast().effectiveFrom())) {
            throw new BusinessRuleViolation("BR10",
                    "A nova versão do contrato tem de entrar em vigor depois da versão " + versions.getLast().number() + ".");
        }
        return new ContractVersion(versions.size() + 1, effectiveFrom, terms, author, publishedAt);
    }

    public List<ContractChange> changesFor(int versionNumber) {
        if (versionNumber <= 1 || versionNumber > versions.size()) {
            return List.of();
        }
        return diff(versions.get(versionNumber - 2).terms(), versions.get(versionNumber - 1).terms());
    }

    public static List<ContractChange> diff(ContractTerms previous, ContractTerms current) {
        List<ContractChange> changes = new ArrayList<>();
        for (TermField field : FIELDS) {
            String before = field.reader().apply(previous);
            String after = field.reader().apply(current);
            if (!Objects.equals(before, after)) {
                changes.add(new ContractChange(field.name(), before, after));
            }
        }
        return List.copyOf(changes);
    }

    private record TermField(String name, Function<ContractTerms, String> reader) {
    }
}
