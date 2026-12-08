package pt.marazul.fleet.infrastructure;

import org.springframework.stereotype.Component;
import pt.marazul.contract.api.ContractFacade;
import pt.marazul.fleet.application.LowBatteryThresholdPort;

@Component
public class ContractLowBatteryThresholdAdapter implements LowBatteryThresholdPort {
    private final ContractFacade contract;

    public ContractLowBatteryThresholdAdapter(ContractFacade contract) {
        this.contract = contract;
    }

    @Override
    public int minimumBatteryPercentage() {
        return contract.current().minimumBatteryPercentage();
    }
}
