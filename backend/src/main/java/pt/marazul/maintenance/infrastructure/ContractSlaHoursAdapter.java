package pt.marazul.maintenance.infrastructure;

import org.springframework.stereotype.Component;
import pt.marazul.contract.api.ContractFacade;
import pt.marazul.contract.api.ContractView;
import pt.marazul.maintenance.application.SlaHours;
import pt.marazul.maintenance.domain.Severity;

@Component
class ContractSlaHoursAdapter implements SlaHours {
    private final ContractFacade contract;

    ContractSlaHoursAdapter(ContractFacade contract) {
        this.contract = contract;
    }

    @Override
    public int hoursFor(Severity severity) {
        ContractView view = contract.current();
        return switch (severity) {
            case CRITICAL -> view.slaCriticalHours();
            case NORMAL -> view.slaNormalHours();
            case PLANNED -> view.slaPlannedHours();
        };
    }
}
