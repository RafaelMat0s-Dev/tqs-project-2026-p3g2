package pt.marazul.cucumber.steps;

import io.cucumber.java.pt.Dado;
import io.cucumber.java.pt.Então;
import io.cucumber.java.pt.Quando;
import io.restassured.response.Response;
import pt.marazul.fleet.api.FleetApi;
import pt.marazul.network.application.LocationService;
import pt.marazul.network.domain.Location;
import pt.marazul.support.GbfsSchemas;
import pt.marazul.support.HubFixtures;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

public class GbfsSteps {
    private static final List<String> FORBIDDEN = List.of(
            "guest", "hóspede", "Marta", "price", "cents", "pricing", "deposit", "unlock", "per_minute", "€");

    private final ApiSteps api;
    private final LocationService locations;
    private final FleetApi fleet;
    private final Map<String, String> feeds = new LinkedHashMap<>();
    private String hub;

    public GbfsSteps(ApiSteps api, LocationService locations, FleetApi fleet) {
        this.api = api;
        this.locations = locations;
        this.fleet = fleet;
    }

    @Dado("um hub do feed com {int} docas e {int} bicicletas estacionadas")
    public void umHubDoFeed(int docks, int bikes) {
        hub = HubFixtures.uniqueHub("São Brás");
        locations.register(Location.hub(hub, "São Brás", 32.65, -16.91, docks));
        for (int i = 0; i < bikes; i++) {
            HubFixtures.registerActive(fleet, hub, "E_BIKE");
        }
    }

    @Quando("leio todos os feeds anunciados")
    public void leioTodosOsFeeds() {
        Response discovery = given().get("/gbfs/v3/gbfs.json");
        discovery.then().statusCode(200);
        feeds.put("gbfs", discovery.asString());
        List<Map<String, String>> announced = discovery.jsonPath().getList("data.feeds");
        announced.forEach(feed -> feeds.put(feed.get("name"),
                given().get(feed.get("url")).then().statusCode(200).extract().asString()));
    }

    @Então("o feed anuncia {string}, {string} e {string}")
    public void oFeedAnuncia(String first, String second, String third) {
        assertThat(api.lastResponse().jsonPath().getList("data.feeds.name", String.class))
                .containsExactlyInAnyOrder(first, second, third);
    }

    @Então("esse hub tem {int} docas livres no feed")
    public void esseHubTemDocasLivres(int free) {
        Map<String, Object> station = api.lastResponse().jsonPath()
                .getMap("data.stations.find { it.station_id == '" + hub + "' }");
        assertThat(station).containsEntry("num_docks_available", free);
    }

    @Então("cada feed é válido segundo o esquema oficial")
    public void cadaFeedEValido() {
        assertThat(feeds).hasSize(4)
                .allSatisfy((name, json) -> assertThat(GbfsSchemas.errors(name, json)).as(name).isEmpty());
    }

    @Então("nenhum feed contém dados de hóspedes nem preços")
    public void nenhumFeedContemDadosDeHospedesNemPrecos() {
        assertThat(feeds).hasSize(4).allSatisfy((name, json) -> FORBIDDEN.forEach(word ->
                assertThat(json).as(name).doesNotContainIgnoringCase(word)));
    }
}
