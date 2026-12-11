package pt.marazul.autonomy.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;

@RestController
@RequestMapping("/api/hubs/{hubId}/percurso")
@Tag(name = "Pesquisa de bicicletas", description = "Pesquisa das bicicletas que o hóspede pode reservar num hub, e a bateria que um percurso exige (regras BR1, BR3 e BR4). Aceita sessão de hóspede ou da equipa.")
@SecurityRequirement(name = "guestBearer")
@SecurityRequirement(name = "staffSession")
public class RouteController {
    private final AutonomyApi autonomy;

    public RouteController(AutonomyApi autonomy) {
        this.autonomy = autonomy;
    }

    @GetMapping
    @Operation(summary = "Bateria necessária para ir de um hub a um destino",
            description = "Calcula o consumo do troço de ida e a bateria mínima, em %, que a bicicleta precisa para chegar ao destino (BR3). Se o destino é um ponto de interesse sem hub, a bateria também cobre o regresso ao hub de origem mais a margem do contrato (BR4). Se não há troço registado entre os dois locais, `known` vem a `false` e os restantes valores a `null`; não é um erro.",
            parameters = {@Parameter(name = "hubId", in = ParameterIn.PATH, description = "Código do hub de origem", example = "hotel-alvina-mar"), @Parameter(name = "destino", in = ParameterIn.QUERY, description = "Código do hub ou do ponto de interesse de destino (opcional)", example = "miradouro-da-costa-norte")})
    @ApiResponse(responseCode = "200", description = "Percurso calculado ou `known=false` se não há troço registado")
    @ApiResponse(responseCode = "401", description = "Sem sessão: entre como hóspede (POST /api/auth/guest) ou como equipa (POST /api/auth/login)")
    public RouteView route(@PathVariable String hubId, @RequestParam(name = "destino", required = false) String destination) {
        return autonomy.route(hubId, destination)
                .map(route -> new RouteView(hubId, destination, true,
                        BigDecimal.valueOf(route.consumptionTenthsPp(), 1), route.requiredBatteryPercentage()))
                .orElseGet(() -> new RouteView(hubId, destination, false, null, null));
    }

    @Schema(description = "Bateria que um percurso exige")
    public record RouteView(@Schema(description = "Código do hub de origem") String origin, @Schema(description = "Código do destino pedido; `null` se o pedido não trouxe `destino`") String destination, @Schema(description = "`false` quando não há troço registado entre a origem e o destino") boolean known, @Schema(description = "Consumo da ida em pontos percentuais de bateria, com uma casa decimal (BR2)") BigDecimal consumptionPp,
                            @Schema(description = "Bateria mínima, em %, que a bicicleta precisa para fazer o percurso (BR3/BR4)") Integer requiredBatteryPercentage) {
    }
}
