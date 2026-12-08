package pt.marazul.contract.application;

public interface ContractMetrics {
    void published();

    void rejected(String rule);
}
