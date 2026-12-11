package pt.marazul.contract.api;

import pt.marazul.contract.domain.ContractVersion;

import java.time.Instant;
import java.util.List;

public record ContractVersionHistoryView(
        int version,
        Instant effectiveFrom,
        Instant publishedAt,
        String author,
        List<ContractChangeView> changes,
        ContractView contract) {

    static ContractVersionHistoryView from(ContractVersion version, List<ContractChangeView> changes) {
        return new ContractVersionHistoryView(
                version.number(),
                version.effectiveFrom(),
                version.publishedAt(),
                version.author(),
                changes,
                ContractView.from(version));
    }
}
