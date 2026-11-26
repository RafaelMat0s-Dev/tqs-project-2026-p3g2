package pt.marazul.contract.api;

import java.time.Duration;

public interface ContractFacade {
    Duration pickupWindow();

    AgeRules ageRules();
}
