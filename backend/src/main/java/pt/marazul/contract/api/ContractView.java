package pt.marazul.contract.api;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import pt.marazul.contract.domain.ContractTerms;
import pt.marazul.contract.domain.ContractVersion;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;

@Schema(description = "Uma versão do contrato")
public record ContractView(
        @Schema(description = "Número da versão, a partir de 1 e sem falhas") int version,
        @Schema(description = "Instante em que a versão entrou em vigor (UTC)") Instant effectiveFrom,
        @Schema(description = "Preço fixo do desbloqueio, em cêntimos (BR10)") int unlockFeeCents,
        @Schema(description = "Preço por minuto de viagem, em cêntimos; conta cada minuto iniciado (BR10)") int perMinuteCents,
        @Schema(description = "Caução pré-autorizada na reserva, em cêntimos (BR9)") int depositCents,
        @Schema(description = "Sobretaxa por minuto além da duração máxima e da tolerância, em cêntimos (BR11)") int surchargePerMinuteCents,
        @Schema(description = "Minutos de tolerância depois da duração máxima antes de a sobretaxa começar (BR11)") int surchargeToleranceMinutes,
        @Schema(description = "Limite da sobretaxa, em cêntimos (BR11)") int surchargeCapCents,
        @Schema(description = "Prazo de reparação de um bilhete crítico, em horas de operação; pelo menos 1 (BR15)") int slaCriticalHours,
        @Schema(description = "Prazo de reparação de um bilhete normal, em horas de operação; pelo menos 1 (BR15)") int slaNormalHours,
        @Schema(description = "Prazo de reparação de um bilhete planeado, em horas de operação; pelo menos 1 (BR15)") int slaPlannedHours,
        @Schema(description = "Bateria mínima, em %, para uma bicicleta ser reservável; entre 0 e 100 (BR1)") int minimumBatteryPercentage,
        @Schema(description = "Minutos, a contar do início da reserva, em que se pode desbloquear; pelo menos 1 (BR6)") int pickupWindowMinutes,
        @Schema(description = "Duração máxima de uma reserva, em minutos; entre 30 e 480 (BR11)") int maxDurationMinutes,
        @Schema(description = "Idade mínima para reservar; abaixo desta nem com autorização (BR14)") int minimumAge,
        @Schema(description = "Idade a partir da qual o hóspede é adulto e pode autorizar menores (BR14)") int adultAge,
        @Schema(description = "Consumo de bateria por km, em centésimas de ponto percentual (BR2)") int consumptionHundredthsPerKm,
        @Schema(description = "Consumo de bateria por metro de subida, em centésimas de ponto percentual (BR2)") int consumptionHundredthsPerClimbMeter,
        @Schema(description = "Margem de segurança da autonomia, em décimas de ponto percentual: 243 = 24,3 pp; de 0 a 1000 (BR3)") int autonomyMarginTenthsPp,
        @Schema(description = "Hora-limite (HH:mm, hora de Lisboa) a que a bicicleta tem de estar de volta quando o destino é um ponto de interesse (BR5)") @JsonFormat(pattern = "HH:mm") LocalTime returnDeadline,
        @Schema(description = "Velocidade média, em km/h, usada para estimar o regresso e compará-lo com a hora-limite; entre 1 e 100 (BR5)") int roundTripSpeedKmh) {

    static ContractView from(ContractVersion version) {
        ContractTerms terms = version.terms();
        return new ContractView(version.number(), version.effectiveFrom(), terms.unlockFeeCents(),
                terms.perMinuteCents(), terms.depositCents(), terms.surchargePerMinuteCents(),
                terms.surchargeToleranceMinutes(), terms.surchargeCapCents(), terms.slaCriticalHours(),
                terms.slaNormalHours(), terms.slaPlannedHours(), terms.minimumBatteryPercentage(),
                terms.pickupWindowMinutes(), terms.maxDurationMinutes(), terms.minimumAge(), terms.adultAge(),
                terms.consumptionHundredthsPerKm(), terms.consumptionHundredthsPerClimbMeter(),
                terms.autonomyMarginTenthsPp(), terms.returnDeadline(), terms.roundTripSpeedKmh());
    }

    public Duration maxDuration() {
        return Duration.ofMinutes(maxDurationMinutes);
    }

    public Duration pickupWindow() {
        return Duration.ofMinutes(pickupWindowMinutes);
    }
}
