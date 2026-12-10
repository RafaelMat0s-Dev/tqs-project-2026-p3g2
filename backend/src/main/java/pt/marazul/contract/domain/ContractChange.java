package pt.marazul.contract.domain;

public record ContractChange(String field, String previousValue, String newValue) {
}
