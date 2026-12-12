package pt.marazul.fleet.api;

import io.swagger.v3.oas.annotations.media.Schema;
@Schema(description = "Limiar de bateria baixa")
public record LowBatteryThresholdView(@Schema(description = "Bateria mínima, em %, do contrato em vigor (BR1)") int minimumBatteryPercentage) { }
