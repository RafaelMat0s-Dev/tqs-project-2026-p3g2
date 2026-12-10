package pt.marazul.contract.domain;

import pt.marazul.shared.domain.BusinessRuleViolation;

import java.time.Duration;

public record ContractTerms(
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

    public ContractTerms {
        require(unlockFeeCents >= 0, "BR10", "O preço de desbloqueio não pode ser negativo.");
        require(perMinuteCents >= 0, "BR10", "O preço por minuto não pode ser negativo.");
        require(depositCents >= 0, "BR9", "A caução não pode ser negativa.");
        require(surchargePerMinuteCents >= 0, "BR11", "A sobretaxa por minuto não pode ser negativa.");
        require(surchargeToleranceMinutes >= 0, "BR11", "A tolerância da sobretaxa não pode ser negativa.");
        require(surchargeCapCents >= 0, "BR11", "O limite da sobretaxa não pode ser negativo.");
        require(slaCriticalHours >= 1, "BR15", "O prazo crítico tem de ter pelo menos 1 hora de operação.");
        require(slaNormalHours >= 1, "BR15", "O prazo normal tem de ter pelo menos 1 hora de operação.");
        require(slaPlannedHours >= 1, "BR15", "O prazo planeado tem de ter pelo menos 1 hora de operação.");
        require(minimumBatteryPercentage >= 0 && minimumBatteryPercentage <= 100, "BR1",
                "O mínimo de bateria tem de estar entre 0 % e 100 %.");
        require(pickupWindowMinutes >= 1, "BR6", "A janela de levantamento tem de ter pelo menos 1 minuto.");
        require(maxDurationMinutes >= 30 && maxDurationMinutes <= 480, "BR11",
                "A duração máxima da reserva tem de estar entre 30 e 480 minutos.");
        require(minimumAge >= 0, "BR14", "A idade mínima para reservar não pode ser negativa.");
        require(adultAge >= minimumAge, "BR14", "A idade adulta não pode ser inferior à idade mínima para reservar.");
        require(consumptionHundredthsPerKm >= 0, "BR2", "O consumo por km não pode ser negativo.");
        require(consumptionHundredthsPerClimbMeter >= 0, "BR2",
                "O consumo por metro de subida não pode ser negativo.");
        require(autonomyMarginTenthsPp >= 0 && autonomyMarginTenthsPp <= 1000, "BR3",
                "A margem de autonomia tem de estar entre 0 e 100 pontos percentuais.");
    }

    public ContractTerms withUsageRules(int newMaxDurationMinutes, int newMinimumAge, int newAdultAge) {
        return new ContractTerms(unlockFeeCents, perMinuteCents, depositCents, surchargePerMinuteCents,
                surchargeToleranceMinutes, surchargeCapCents, slaCriticalHours, slaNormalHours, slaPlannedHours,
                minimumBatteryPercentage, pickupWindowMinutes, newMaxDurationMinutes, newMinimumAge, newAdultAge,
                consumptionHundredthsPerKm, consumptionHundredthsPerClimbMeter, autonomyMarginTenthsPp);
    }

    public Duration maxDuration() {
        return Duration.ofMinutes(maxDurationMinutes);
    }

    public Duration pickupWindow() {
        return Duration.ofMinutes(pickupWindowMinutes);
    }

    private static void require(boolean valid, String rule, String message) {
        if (!valid) {
            throw new BusinessRuleViolation(rule, message);
        }
    }
}
