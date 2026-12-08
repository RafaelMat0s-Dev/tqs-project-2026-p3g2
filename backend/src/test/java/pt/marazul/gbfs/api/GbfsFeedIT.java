package pt.marazul.gbfs.api;

import io.restassured.response.Response;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import pt.marazul.fleet.api.FleetApi;
import pt.marazul.network.application.LocationService;
import pt.marazul.network.domain.Location;
import pt.marazul.support.GbfsSchemas;
import pt.marazul.support.HubFixtures;
import pt.marazul.support.TestcontainersConfiguration;

import java.util.List;
import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
class GbfsFeedIT {

    @LocalServerPort
    private int port;

    @Autowired
    private LocationService locations;

    @Autowired
    private FleetApi fleet;

    @Autowired
    private ApplicationEventPublisher events;

    @ParameterizedTest
    @ValueSource(strings = {"gbfs", "system_information", "station_information", "station_status"})
    void everyFeedIsPublicAndMatchesTheOfficialSchema(String feed) {
        hubWithBikes(12, 2);

        Response response = read(feed);

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.contentType()).startsWith("application/json");
        assertThat(GbfsSchemas.errors(feed, response.asString())).isEmpty();
    }

    @Test
    void theDiscoveryFeedLinksToTheServerThatAnswered() {
        List<String> urls = read("gbfs").jsonPath().getList("data.feeds.url", String.class);

        assertThat(urls).hasSize(3).allSatisfy(url -> {
            assertThat(url).startsWith("http://localhost:" + port + "/gbfs/v3/");
            assertThat(given().get(url).statusCode()).isEqualTo(200);
        });
    }

    @ParameterizedTest
    @CsvSource({"12, 9, 3", "4, 0, 4", "4, 4, 0", "4, 5, 0"})
    void freeDocksAreTheDocksMinusTheParkedBikes(int docks, int parked, int free) {
        String hub = hubWithBikes(docks, parked);

        assertThat(station("station_status", hub)).containsEntry("num_docks_available", free);
        assertThat(station("station_information", hub)).containsEntry("capacity", docks);
    }

    @ParameterizedTest
    @CsvSource({"24, 0", "25, 1"})
    void onlyBikesThatCanBeReservedCountAsAvailable(int battery, int available) {
        String hub = register(12);
        HubFixtures.availableBike(fleet, events, hub, "E_BIKE", battery);

        assertThat(station("station_status", hub))
                .containsEntry("num_vehicles_available", available)
                .containsEntry("num_docks_available", 11);
    }

    @Test
    void pointsOfInterestAreNotStations() {
        String viewpoint = HubFixtures.uniqueHub("Miradouro da Costa Norte");
        locations.register(Location.pointOfInterest(viewpoint, "Miradouro da Costa Norte", 32.85, -17.02));

        assertThat(read("station_information").jsonPath().getList("data.stations.station_id", String.class))
                .doesNotContain(viewpoint);
    }

    private String register(int docks) {
        String hub = HubFixtures.uniqueHub("São Brás");
        locations.register(Location.hub(hub, "São Brás", 32.65, -16.91, docks));
        return hub;
    }

    private String hubWithBikes(int docks, int parked) {
        String hub = register(docks);
        for (int i = 0; i < parked; i++) {
            HubFixtures.registerActive(fleet, hub, "E_BIKE");
        }
        return hub;
    }

    private Response read(String feed) {
        return given().port(port).get("/gbfs/v3/" + feed + ".json");
    }

    private Map<String, Object> station(String feed, String hub) {
        return read(feed).jsonPath().getMap("data.stations.find { it.station_id == '" + hub + "' }");
    }
}
