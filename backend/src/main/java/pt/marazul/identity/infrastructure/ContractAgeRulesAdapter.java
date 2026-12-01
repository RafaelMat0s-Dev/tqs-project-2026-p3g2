package pt.marazul.identity.infrastructure;

import org.springframework.stereotype.Component;
import pt.marazul.contract.api.AgeRules;
import pt.marazul.contract.api.ContractFacade;
import pt.marazul.identity.application.AgeRulesPort;
import pt.marazul.identity.domain.AgePolicy;

@Component
public class ContractAgeRulesAdapter implements AgeRulesPort {
    private final ContractFacade contract;

    public ContractAgeRulesAdapter(ContractFacade contract) {
        this.contract = contract;
    }

    @Override
    public AgePolicy policy() {
        AgeRules rules = contract.ageRules();
        return new AgePolicy(rules.minimumAge(), rules.adultAge());
    }
}
