package pt.marazul.contract.api;

import io.swagger.v3.oas.annotations.media.Schema;
import pt.marazul.contract.domain.ContractVersion;

import java.time.Instant;
import java.util.List;

@Schema(description = "Uma versão do contrato com a sua autoria e o que mudou")
public record ContractVersionHistoryView(
        @Schema(description = "Número da versão, a partir de 1 e sem falhas") int version,
        @Schema(description = "Instante em que a versão entra em vigor (UTC)") Instant effectiveFrom,
        @Schema(description = "Instante em que a versão foi publicada (UTC)") Instant publishedAt,
        @Schema(description = "Quem publicou a versão; `null` se não ficou registado") String author,
        @Schema(description = "Valores que mudaram face à versão anterior; vazio na versão 1") List<ContractChangeView> changes,
        @Schema(description = "Todos os valores da versão") ContractView contract) {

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
