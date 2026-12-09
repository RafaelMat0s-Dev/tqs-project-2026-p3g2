package pt.marazul.gbfs.application;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pt.marazul.gbfs.domain.Station;
import pt.marazul.gbfs.domain.SystemProfile;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GbfsServiceTest {
    private static final SystemProfile SYSTEM =
            new SystemProfile("marazul", "MarAzul", "pt", "24/7", "marazul-feed@example.org", "Europe/Lisbon");

    @Mock
    private NetworkStationsPort network;

    @Test
    void listsTheStationsByIdentifier() {
        when(network.stations()).thenReturn(List.of(station("sao-bras"), station("hotel-alvina-mar")));

        assertThat(service().stations()).extracting(Station::id).containsExactly("hotel-alvina-mar", "sao-bras");
    }

    @Test
    void reportsTheClockInstantToTheSecond() {
        assertThat(service().now()).isEqualTo(Instant.parse("2026-12-08T10:00:07Z"));
        assertThat(service().system()).isEqualTo(SYSTEM);
    }

    private GbfsService service() {
        return new GbfsService(network, SYSTEM,
                Clock.fixed(Instant.parse("2026-12-08T10:00:07.987Z"), ZoneOffset.UTC));
    }

    private static Station station(String id) {
        return new Station(id, id, 32.65, -16.91, 12, 3, 9);
    }
}
