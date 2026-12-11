package pt.marazul.contract.api;

import pt.marazul.contract.domain.ContractChange;

public record ContractChangeView(String field, String previousValue, String newValue) {
    static ContractChangeView from(ContractChange change) {
        return new ContractChangeView(change.field(), change.previousValue(), change.newValue());
    }
}
