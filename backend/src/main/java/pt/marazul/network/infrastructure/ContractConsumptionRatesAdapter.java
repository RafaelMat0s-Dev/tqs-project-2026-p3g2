package pt.marazul.network.infrastructure;

import org.springframework.stereotype.Component;
import pt.marazul.contract.api.ContractFacade;
import pt.marazul.contract.api.ContractView;
import pt.marazul.network.application.ConsumptionRatesPort;
import pt.marazul.network.domain.ConsumptionRates;

@Component
public class ContractConsumptionRatesAdapter implements ConsumptionRatesPort {
    private final ContractFacade contract;

    public ContractConsumptionRatesAdapter(ContractFacade contract) {
        this.contract = contract;
    }

    @Override
    public ConsumptionRates current() {
        ContractView view = contract.current();
        return new ConsumptionRates(view.consumptionHundredthsPerKm(), view.consumptionHundredthsPerClimbMeter());
    }
}
