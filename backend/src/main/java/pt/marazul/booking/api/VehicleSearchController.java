package pt.marazul.booking.api;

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
import pt.marazul.booking.application.VehicleSearchService;
import pt.marazul.booking.domain.HubVehicle;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@RestController
@RequestMapping("/api/hubs")
@Tag(name = "Pesquisa de bicicletas", description = "Pesquisa das bicicletas que o hóspede pode reservar num hub, e a bateria que um percurso exige (regras BR1, BR3 e BR4). Aceita sessão de hóspede ou da equipa.")
@SecurityRequirement(name = "guestBearer")
@SecurityRequirement(name = "staffSession")
public class VehicleSearchController {
    private final VehicleSearchService search;

    public VehicleSearchController(VehicleSearchService search) {
        this.search = search;
    }

    @GetMapping("/{hubId}/vehicles")
    @Operation(summary = "Pesquisar as bicicletas reserváveis de um hub",
            description = "Só devolve bicicletas `AVAILABLE` do hub, sem reserva a ocupá-las nas próximas horas (até à duração máxima do contrato) e com a bateria igual ou superior ao mínimo do contrato em vigor (BR1). Com `destino`, a bateria mínima passa a ser a maior entre esse mínimo e a que o percurso exige (BR3 para um hub, BR4 para um ponto de interesse sem hub); se não há troço para o destino, a lista vem vazia. Um hub desconhecido também devolve lista vazia.",
            parameters = {@Parameter(name = "hubId", in = ParameterIn.PATH, description = "Código do hub", example = "hotel-alvina-mar"), @Parameter(name = "type", in = ParameterIn.QUERY, description = "Tipo de bicicleta a filtrar (opcional); sem este parâmetro vêm todos os tipos", example = "eletrica"), @Parameter(name = "destino", in = ParameterIn.QUERY, description = "Código do hub ou ponto de interesse de destino (opcional); filtra pela autonomia necessária", example = "miradouro-da-costa-norte")})
    @ApiResponse(responseCode = "200", description = "Bicicletas reserváveis (pode ser lista vazia)")
    @ApiResponse(responseCode = "401", description = "Sem sessão: entre como hóspede (POST /api/auth/guest) ou como equipa (POST /api/auth/login)")
    public List<AvailableVehicleView> search(@PathVariable String hubId, @RequestParam(required = false) String type,
                                              @RequestParam(required = false) String destino) {
        return search.search(hubId, Optional.ofNullable(type), Optional.ofNullable(destino)).stream().map(AvailableVehicleView::from).toList();
    }

    @Schema(description = "Bicicleta que se pode reservar")
    public record AvailableVehicleView(@Schema(description = "Identificador da bicicleta; é o `vehicleId` do pedido de reserva") UUID id, @Schema(description = "Código visível da bicicleta (B-NN)") String code, @Schema(description = "Tipo da bicicleta") String type, @Schema(description = "Bateria no último estado conhecido, de 0 a 100 %") int batteryPercentage) {
        static AvailableVehicleView from(HubVehicle vehicle) {
            return new AvailableVehicleView(vehicle.id(), vehicle.code(), vehicle.type(), vehicle.batteryPercentage());
        }
    }
}
