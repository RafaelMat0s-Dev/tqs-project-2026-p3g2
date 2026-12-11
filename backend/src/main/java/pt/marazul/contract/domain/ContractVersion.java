package pt.marazul.contract.domain;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

public record ContractVersion(int number, Instant effectiveFrom, ContractTerms terms, String author,
                              Instant publishedAt) {
    public ContractVersion {
        if (number < 1) {
            throw new IllegalArgumentException("O número da versão tem de ser positivo.");
        }
        Objects.requireNonNull(effectiveFrom, "effectiveFrom");
        Objects.requireNonNull(terms, "terms");
        author = author == null || author.isBlank() ? null : author.trim();
        publishedAt = (publishedAt == null ? effectiveFrom : publishedAt).truncatedTo(ChronoUnit.MICROS);
    }

    public ContractVersion(int number, Instant effectiveFrom, ContractTerms terms) {
        this(number, effectiveFrom, terms, null, effectiveFrom);
    }
}
