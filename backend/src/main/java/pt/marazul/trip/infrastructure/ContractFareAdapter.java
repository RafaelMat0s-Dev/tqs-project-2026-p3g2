package pt.marazul.trip.infrastructure;

import org.springframework.stereotype.Component;
import pt.marazul.contract.api.ContractFacade;
import pt.marazul.trip.application.FarePort;
import pt.marazul.trip.domain.Fare;
import pt.marazul.trip.domain.Surcharge;

@Component
class ContractFareAdapter implements FarePort {
    private final ContractFacade contract;

    ContractFareAdapter(ContractFacade contract) {
        this.contract = contract;
    }

    @Override
    public Fare forContractVersion(int contractVersion) {
        return contract.version(contractVersion)
                .map(terms -> new Fare(terms.unlockFeeCents(), terms.perMinuteCents(),
                        new Surcharge(terms.maxDurationMinutes(), terms.surchargeToleranceMinutes(),
                                terms.surchargePerMinuteCents(), terms.surchargeCapCents())))
                .orElseThrow(() -> new IllegalStateException("Não existe a versão " + contractVersion + " do contrato."));
    }
}
