package pt.marazul.gbfs.application;

import org.springframework.stereotype.Service;
import pt.marazul.gbfs.domain.Station;
import pt.marazul.gbfs.domain.SystemProfile;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;

@Service
public class GbfsService {
    private final NetworkStationsPort network;
    private final SystemProfile system;
    private final Clock clock;

    public GbfsService(NetworkStationsPort network, SystemProfile system, Clock clock) {
        this.network = network;
        this.system = system;
        this.clock = clock;
    }

    public SystemProfile system() {
        return system;
    }

    public List<Station> stations() {
        return network.stations().stream().sorted(Comparator.comparing(Station::id)).toList();
    }

    public Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.SECONDS);
    }
}
