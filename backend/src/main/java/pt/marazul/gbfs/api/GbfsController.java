package pt.marazul.gbfs.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import pt.marazul.gbfs.application.GbfsService;
import pt.marazul.gbfs.domain.Station;
import pt.marazul.gbfs.domain.SystemProfile;

import java.time.Instant;
import java.util.List;
import java.util.stream.Stream;

@RestController
@RequestMapping("/gbfs/v3")
@Tag(name = "Feed GBFS", description = "Estado da rede no formato aberto GBFS v3.0, para aplicações de turismo (US-E12-01). Público, sem sessão, sem dados de hóspedes nem preços. Comece sempre por `gbfs.json` e siga os endereços que ele anuncia. `ttl` é 0: os valores calculam-se em cada pedido.")
public class GbfsController {
    private static final String SYSTEM_INFORMATION = "system_information";
    private static final String STATION_INFORMATION = "station_information";
    private static final String STATION_STATUS = "station_status";

    private final GbfsService service;

    public GbfsController(GbfsService service) {
        this.service = service;
    }

    @GetMapping("/gbfs.json")
    @Operation(summary = "Descoberta dos feeds",
            description = "Lista os endereços dos outros três feeds.")
    @ApiResponse(responseCode = "200", description = "Endereços dos feeds")
    public GbfsEnvelope<GbfsViews.Discovery> discovery() {
        List<GbfsViews.Feed> feeds = Stream.of(SYSTEM_INFORMATION, STATION_INFORMATION, STATION_STATUS)
                .map(name -> new GbfsViews.Feed(name, ServletUriComponentsBuilder.fromCurrentContextPath()
                        .path("/gbfs/v3/" + name + ".json").toUriString()))
                .toList();
        return GbfsEnvelope.of(service.now(), new GbfsViews.Discovery(feeds));
    }

    @GetMapping("/" + SYSTEM_INFORMATION + ".json")
    @Operation(summary = "Informação do sistema",
            description = "Nome, idioma, horário, contacto de quem publica o feed (variável GBFS_CONTACT_EMAIL) e fuso horário.")
    @ApiResponse(responseCode = "200", description = "Informação do sistema")
    public GbfsEnvelope<GbfsViews.SystemInformation> systemInformation() {
        SystemProfile system = service.system();
        return GbfsEnvelope.of(service.now(), new GbfsViews.SystemInformation(system.systemId(),
                List.of(system.language()), text(system.name()), system.openingHours(), system.feedContactEmail(),
                system.timezone()));
    }

    @GetMapping("/" + STATION_INFORMATION + ".json")
    @Operation(summary = "Hubs (informação fixa)",
            description = "Código, nome, coordenadas e lotação de cada hub. Os pontos de interesse não aparecem, porque não aceitam devoluções.")
    @ApiResponse(responseCode = "200", description = "Hubs da rede")
    public GbfsEnvelope<GbfsViews.StationList<GbfsViews.StationInformation>> stationInformation() {
        List<GbfsViews.StationInformation> stations = service.stations().stream()
                .map(station -> new GbfsViews.StationInformation(station.id(), text(station.name()),
                        station.latitude(), station.longitude(), station.capacity()))
                .toList();
        return GbfsEnvelope.of(service.now(), new GbfsViews.StationList<>(stations));
    }

    @GetMapping("/" + STATION_STATUS + ".json")
    @Operation(summary = "Estado dos hubs (muda a cada pedido)",
            description = "`num_vehicles_available` conta as bicicletas que um hóspede consegue reservar (disponíveis e com a bateria mínima do contrato, BR1). `num_docks_available` são as docas do hub menos as bicicletas estacionadas, incluindo as em manutenção.")
    @ApiResponse(responseCode = "200", description = "Estado dos hubs")
    public GbfsEnvelope<GbfsViews.StationList<GbfsViews.StationStatus>> stationStatus() {
        Instant now = service.now();
        List<GbfsViews.StationStatus> stations = service.stations().stream()
                .map(station -> status(station, now))
                .toList();
        return GbfsEnvelope.of(now, new GbfsViews.StationList<>(stations));
    }

    private static GbfsViews.StationStatus status(Station station, Instant now) {
        return new GbfsViews.StationStatus(station.id(), station.vehiclesAvailable(), station.docksAvailable(),
                true, true, true, now);
    }

    private List<GbfsViews.Text> text(String value) {
        return List.of(new GbfsViews.Text(value, service.system().language()));
    }
}
