package pt.marazul.network.api;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;

@Schema(description = "Troço entre dois locais")
public record SegmentView(@Schema(description = "Código do local de partida") String fromCode, @Schema(description = "Código do local de chegada") String toCode, @Schema(description = "Distância em metros") int distanceMeters, @Schema(description = "Subida acumulada em metros") int climbMeters, @Schema(description = "Descida acumulada em metros") int descentMeters,
                          @Schema(description = "Consumo estimado em pontos percentuais de bateria, com uma casa decimal") BigDecimal consumptionPp) {
}
