package pt.marazul.support;

import pt.marazul.contract.api.ContractFacade;
import pt.marazul.contract.api.ContractView;
import pt.marazul.contract.domain.ContractTerms;

import java.time.Instant;
import java.time.LocalTime;
import java.util.Optional;

public class FixedContractFacade implements ContractFacade {
    private final ContractView view;

    public FixedContractFacade() {
        this(ContractFixtures.v1Terms().minimumBatteryPercentage());
    }

    public FixedContractFacade(int minimumBatteryPercentage) {
        this.view = new ContractView(1, ContractFixtures.V1_EFFECTIVE_FROM, 100, 5, 2500, 10, 5, 2500, 4, 24, 72,
                minimumBatteryPercentage, 15, 240, 16, 18, 150, 6, 150, LocalTime.of(18, 0), 15);
    }

    public FixedContractFacade(ContractTerms terms) {
        this.view = new ContractView(1, ContractFixtures.V1_EFFECTIVE_FROM, terms.unlockFeeCents(),
                terms.perMinuteCents(), terms.depositCents(), terms.surchargePerMinuteCents(),
                terms.surchargeToleranceMinutes(), terms.surchargeCapCents(), terms.slaCriticalHours(),
                terms.slaNormalHours(), terms.slaPlannedHours(), terms.minimumBatteryPercentage(),
                terms.pickupWindowMinutes(), terms.maxDurationMinutes(), terms.minimumAge(), terms.adultAge(),
                terms.consumptionHundredthsPerKm(), terms.consumptionHundredthsPerClimbMeter(),
                terms.autonomyMarginTenthsPp(), terms.returnDeadline(), terms.roundTripSpeedKmh());
    }

    @Override
    public ContractView current() {
        return view;
    }

    @Override
    public ContractView inForceAt(Instant instant) {
        return view;
    }

    @Override
    public Optional<ContractView> version(int number) {
        return number == view.version() ? Optional.of(view) : Optional.empty();
    }
}
