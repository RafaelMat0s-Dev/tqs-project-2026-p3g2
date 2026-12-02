package pt.marazul.network.domain;

import pt.marazul.shared.domain.BusinessRuleViolation;

public record ConsumptionRates(int hundredthsPerKm, int hundredthsPerClimbMeter) {
    public ConsumptionRates {
        if (hundredthsPerKm < 0 || hundredthsPerClimbMeter < 0) {
            throw new BusinessRuleViolation("BR2", "Os coeficientes de consumo não podem ser negativos.");
        }
    }
}