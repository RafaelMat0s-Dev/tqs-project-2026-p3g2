package pt.marazul.contract.api;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
public class ConfiguredContractFacade implements ContractFacade {
    private final Duration pickupWindow;
    private final AgeRules ageRules;

    public ConfiguredContractFacade(@Value("${marazul.contract.pickup-window:15m}") Duration pickupWindow,
                                    @Value("${marazul.contract.minimum-age:16}") int minimumAge,
                                    @Value("${marazul.contract.adult-age:18}") int adultAge) {
        this.pickupWindow = pickupWindow;
        this.ageRules = new AgeRules(minimumAge, adultAge);
    }

    @Override
    public Duration pickupWindow() {
        return pickupWindow;
    }

    @Override
    public AgeRules ageRules() {
        return ageRules;
    }
}
