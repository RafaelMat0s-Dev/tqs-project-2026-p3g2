package pt.marazul.contract.api;

import io.swagger.v3.oas.annotations.media.Schema;
import pt.marazul.contract.domain.ContractChange;

@Schema(description = "Um valor do contrato que mudou face à versão anterior")
public record ContractChangeView(
        @Schema(description = "Nome do campo, como em ContractView (ex.: perMinuteCents)") String field,
        @Schema(description = "Valor na versão anterior, em texto") String previousValue,
        @Schema(description = "Valor nesta versão, em texto") String newValue) {
    static ContractChangeView from(ContractChange change) {
        return new ContractChangeView(change.field(), change.previousValue(), change.newValue());
    }
}
