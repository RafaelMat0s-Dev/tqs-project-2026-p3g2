package pt.marazul.contract.api;

import pt.marazul.contract.domain.ContractTerms;
import pt.marazul.contract.domain.ContractVersion;

import java.time.Duration;
import java.time.Instant;

public record ContractView(
        int version,
        Instant effectiveFrom,
        int unlockFeeCents,
        int perMinuteCents,
        int depositCents,
        int surchargePerMinuteCents,
        int surchargeToleranceMinutes,
        int surchargeCapCents,
        int slaCriticalHours,
        int slaNormalHours,
        int slaPlannedHours,
        int minimumBatteryPercentage,
        int pickupWindowMinutes,
        int maxDurationMinutes,
        int minimumAge,
        int adultAge,
        int consumptionHundredthsPerKm,
        int consumptionHundredthsPerClimbMeter,
        int autonomyMarginTenthsPp) {

    static ContractView from(ContractVersion version) {
        ContractTerms terms = version.terms();
        return new ContractView(version.number(), version.effectiveFrom(), terms.unlockFeeCents(),
                terms.perMinuteCents(), terms.depositCents(), terms.surchargePerMinuteCents(),
                terms.surchargeToleranceMinutes(), terms.surchargeCapCents(), terms.slaCriticalHours(),
                terms.slaNormalHours(), terms.slaPlannedHours(), terms.minimumBatteryPercentage(),
                terms.pickupWindowMinutes(), terms.maxDurationMinutes(), terms.minimumAge(), terms.adultAge(),
                terms.consumptionHundredthsPerKm(), terms.consumptionHundredthsPerClimbMeter(),
                terms.autonomyMarginTenthsPp());
    }

    public Duration maxDuration() {
        return Duration.ofMinutes(maxDurationMinutes);
    }

    public Duration pickupWindow() {
        return Duration.ofMinutes(pickupWindowMinutes);
    }
}
