package pt.marazul.network.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import pt.marazul.network.application.LocationAvailability;
import pt.marazul.network.domain.Location;

@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Hub ou ponto de interesse")
public record LocationView(@Schema(description = "Código do local, usado como identificador em toda a API") String code, @Schema(description = "Nome para mostrar") String name, @Schema(description = "`HUB` ou `POINT_OF_INTEREST`") String kind, @Schema(description = "Latitude em graus decimais") double latitude, @Schema(description = "Longitude em graus decimais") double longitude, @Schema(description = "Docas do hub; ausente nos pontos de interesse") Integer docks,
                           @Schema(description = "Docas livres agora; ausente quando não é calculado") Integer freeDocks, @Schema(description = "`true` só nos hubs: pode-se devolver a bicicleta aqui") boolean acceptsReturns) {

    static LocationView of(Location location) {
        return new LocationView(location.code(), location.name(), location.kind().name(), location.latitude(),
                location.longitude(), location.docks(), null, location.acceptsReturns());
    }

    static LocationView of(LocationAvailability availability) {
        Location location = availability.location();
        return new LocationView(location.code(), location.name(), location.kind().name(), location.latitude(),
                location.longitude(), location.docks(), availability.freeDocks(), location.acceptsReturns());
    }
}
