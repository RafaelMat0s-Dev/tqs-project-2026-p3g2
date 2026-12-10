package pt.marazul.trip.infrastructure;

import org.springframework.stereotype.Component;
import pt.marazul.contract.api.ContractFacade;
import pt.marazul.contract.api.ContractView;
import pt.marazul.trip.application.ReturnDeadlinePort;

@Component
public class ContractReturnDeadlineAdapter implements ReturnDeadlinePort {
    private final ContractFacade contract;

    public ContractReturnDeadlineAdapter(ContractFacade contract) {
        this.contract = contract;
    }

    @Override
    public Terms termsFor(int contractVersion) {
        ContractView view = contract.version(contractVersion).orElseThrow(
                () -> new IllegalStateException("A versão " + contractVersion + " do contrato não existe."));
        return new Terms(view.returnDeadline(), view.roundTripSpeedKmh());
    }
}
