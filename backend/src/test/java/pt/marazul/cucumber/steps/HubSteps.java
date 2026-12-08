package pt.marazul.cucumber.steps;

import io.cucumber.java.pt.Dado;
import io.cucumber.java.pt.Então;
import io.cucumber.java.pt.Quando;
import org.springframework.jdbc.core.JdbcTemplate;
import pt.marazul.fleet.api.FleetApi;
import pt.marazul.network.application.LocationService;
import pt.marazul.network.domain.Location;
import pt.marazul.support.HubFixtures;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

public class HubSteps {
    private static final String HOTEL = "Hotel Alvina Mar";
    private static final String VIEWPOINT = "Miradouro da Costa Norte";
    private static final Set<String> NETWORK_FIELDS =
            Set.of("code", "name", "kind", "latitude", "longitude", "docks", "freeDocks", "acceptsReturns");

    private final ApiSteps api;
    private final GuestLoginSteps guest;
    private final LocationService locations;
    private final FleetApi fleet;
    private final JdbcTemplate jdbc;
    private final Map<String, String> codes = new HashMap<>();
    private Throwable insertError;

    public HubSteps(ApiSteps api, GuestLoginSteps guest, LocationService locations, FleetApi fleet, JdbcTemplate jdbc) {
        this.api = api;
        this.guest = guest;
        this.locations = locations;
        this.fleet = fleet;
        this.jdbc = jdbc;
    }

    @Quando("o Rui cria um hub com {int} docas")
    public void oRuiCriaUmHub(int docks) {
        api.envioOPedido("/api/hubs", "{\"code\":\"" + code(HOTEL) + "\",\"name\":\"" + HOTEL
                + "\",\"latitude\":32.65,\"longitude\":-16.91,\"docks\":" + docks + "}");
    }

    @Então("a regra violada é {string}")
    public void aRegraVioladaE(String rule) {
        String actual = api.lastResponse().jsonPath().getString("rule");
        if ("nenhuma".equals(rule)) {
            assertThat(actual).isNull();
        } else {
            assertThat(actual).isEqualTo(rule);
        }
    }

    @Quando("é inserido na base de dados um hub com {int} docas")
    public void eInseridoNaBaseDeDados(int docks) {
        insertError = catchThrowable(() -> jdbc.update("""
                INSERT INTO network_location (code, name, kind, latitude, longitude, docks)
                VALUES (?, ?, 'HUB', 32.65, -16.91, ?)""", code(HOTEL), HOTEL, docks));
    }

    @Então("a inserção é recusada pela restrição de 4 a 40 docas")
    public void aInsercaoERecusada() {
        assertThat(insertError).isNotNull().hasMessageContaining("network_location_hub_docks_4_to_40");
        assertThat(locations.find(code(HOTEL))).isEmpty();
    }

    @Dado("o Miradouro da Costa Norte registado como ponto de interesse")
    public void oMiradouroRegistado() {
        locations.register(Location.pointOfInterest(code(VIEWPOINT), VIEWPOINT, 32.85, -17.02));
    }

    @Dado("que o Hotel Alvina Mar está registado como hub")
    public void oHotelRegistadoComoHub() {
        locations.register(Location.hub(code(HOTEL), HOTEL, 32.65, -16.91, 12));
    }

    @Dado("que o Hotel Alvina Mar está registado como hub com {int} docas e {int} bicicletas")
    public void oHotelComDocasEBicicletas(int docks, int bikes) {
        locations.register(Location.hub(code(HOTEL), HOTEL, 32.65, -16.91, docks));
        for (int i = 0; i < bikes; i++) {
            registerBikeAt(code(HOTEL));
        }
    }

    @Quando("um hóspede autenticado consulta {string}")
    public void umHospedeAutenticadoConsulta(String path) {
        guest.aMartaEstaAutenticadaComoHospede();
        api.consulto(path);
    }

    @Então("o local {string} é um destino")
    public void oLocalEUmDestino(String name) {
        assertThat(location(name)).isNotNull();
    }

    @Então("o local {string} não é um local de devolução")
    public void oLocalNaoEDeDevolucao(String name) {
        assertThat(location(name).get("acceptsReturns")).isEqualTo(false);
        assertThat(location(name)).doesNotContainKey("freeDocks");
    }

    @Então("o hub {string} tem {int} docas livres")
    public void oHubTemDocasLivres(String name, int free) {
        assertThat(location(name).get("acceptsReturns")).isEqualTo(true);
        assertThat(location(name).get("freeDocks")).isEqualTo(free);
    }

    @Então("o local {string} está na lista")
    public void oLocalEstaNaLista(String name) {
        assertThat(location(name)).isNotNull();
    }

    @Então("a resposta não contém dados de outros hóspedes")
    public void naoContemDadosDeOutrosHospedes() {
        List<Map<String, Object>> network = api.lastResponse().jsonPath().getList("$");
        assertThat(network).isNotEmpty().allSatisfy(location -> assertThat(NETWORK_FIELDS).containsAll(location.keySet()));
        assertThat(api.lastResponse().asString()).doesNotContainIgnoringCase("guest").doesNotContain("Marta");
    }

    private String code(String name) {
        return codes.computeIfAbsent(name, HubFixtures::uniqueHub);
    }

    private Map<String, Object> location(String name) {
        String code = code(name);
        List<Map<String, Object>> network = api.lastResponse().jsonPath().getList("$");
        return network.stream().filter(location -> code.equals(location.get("code"))).findFirst()
                .orElseThrow(() -> new AssertionError("O local " + name + " (" + code + ") não está na lista."));
    }

    private void registerBikeAt(String hub) {
        for (int attempt = 0; attempt < 50; attempt++) {
            String bike = "B-" + ThreadLocalRandom.current().nextInt(100, 1000);
            if (fleet.findByCode(bike).isEmpty()) {
                fleet.register(bike, "E_BIKE", hub);
                return;
            }
        }
        throw new IllegalStateException("sem código B-xx livre");
    }
}
