package pt.marazul.gbfs.api;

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
public class GbfsController {
    private static final String SYSTEM_INFORMATION = "system_information";
    private static final String STATION_INFORMATION = "station_information";
    private static final String STATION_STATUS = "station_status";

    private final GbfsService service;

    public GbfsController(GbfsService service) {
        this.service = service;
    }

    @GetMapping("/gbfs.json")
    public GbfsEnvelope<GbfsViews.Discovery> discovery() {
        List<GbfsViews.Feed> feeds = Stream.of(SYSTEM_INFORMATION, STATION_INFORMATION, STATION_STATUS)
                .map(name -> new GbfsViews.Feed(name, ServletUriComponentsBuilder.fromCurrentContextPath()
                        .path("/gbfs/v3/" + name + ".json").toUriString()))
                .toList();
        return GbfsEnvelope.of(service.now(), new GbfsViews.Discovery(feeds));
    }

    @GetMapping("/" + SYSTEM_INFORMATION + ".json")
    public GbfsEnvelope<GbfsViews.SystemInformation> systemInformation() {
        SystemProfile system = service.system();
        return GbfsEnvelope.of(service.now(), new GbfsViews.SystemInformation(system.systemId(),
                List.of(system.language()), text(system.name()), system.openingHours(), system.feedContactEmail(),
                system.timezone()));
    }

    @GetMapping("/" + STATION_INFORMATION + ".json")
    public GbfsEnvelope<GbfsViews.StationList<GbfsViews.StationInformation>> stationInformation() {
        List<GbfsViews.StationInformation> stations = service.stations().stream()
                .map(station -> new GbfsViews.StationInformation(station.id(), text(station.name()),
                        station.latitude(), station.longitude(), station.capacity()))
                .toList();
        return GbfsEnvelope.of(service.now(), new GbfsViews.StationList<>(stations));
    }

    @GetMapping("/" + STATION_STATUS + ".json")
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
