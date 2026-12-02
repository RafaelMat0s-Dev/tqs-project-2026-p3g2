package pt.marazul.network.application;

import pt.marazul.network.domain.ConsumptionRates;

public interface ConsumptionRatesPort {
    ConsumptionRates current();
}
