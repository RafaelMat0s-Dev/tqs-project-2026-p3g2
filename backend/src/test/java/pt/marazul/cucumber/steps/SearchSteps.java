package pt.marazul.cucumber.steps;

import io.cucumber.java.pt.Dado;
import io.cucumber.java.pt.Então;
import io.cucumber.java.pt.Quando;
import org.springframework.context.ApplicationEventPublisher;
import pt.marazul.contract.api.ContractFacade;
import pt.marazul.fleet.api.FleetApi;
import pt.marazul.fleet.api.VehicleView;
import pt.marazul.support.HubFixtures;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

public class SearchSteps {
    private static final Map<String, VehicleView.Status> STATES = Map.of(
            "Manutenção", VehicleView.Status.MAINTENANCE,
            "Inativa", VehicleView.Status.DISABLED,
            "Reservada", VehicleView.Status.RESERVED);

    private final ApiSteps api;
    private final FleetApi fleet;
    private final ApplicationEventPublisher events;
    private final ContractFacade contract;
    private final Map<String, String> hubs = new HashMap<>();
    private final Map<String, VehicleView> bikes = new HashMap<>();
    private String lastHub;

    public SearchSteps(ApiSteps api, FleetApi fleet, ApplicationEventPublisher events, ContractFacade contract) {
        this.api = api;
        this.fleet = fleet;
        this.events = events;
        this.contract = contract;
    }

    @Dado("que o mínimo de bateria para reservar vem do contrato em vigor")
    public void oMinimoVemDoContrato() {
        assertThat(contract.current().minimumBatteryPercentage()).isEqualTo(25);
    }

    @Dado("o hub {string} com bicicletas Disponíveis de {int} % e de {int} %")
    public void bicicletasDisponiveisDe(String hub, int first, int second) {
        available(hub, "E_BIKE", first);
        available(hub, "E_BIKE", second);
    }

    @Dado("o hub {string} com uma bicicleta Disponível com {int} % de bateria")
    public void umaBicicletaDisponivelCom(String hub, int battery) {
        available(hub, "E_BIKE", battery);
    }

    @Dado("o hub {string} com a bicicleta {string} em {string}")
    public void aBicicletaEm(String hub, String alias, String state) {
        VehicleView bike = available(hub, "E_BIKE", 80);
        switch (STATES.get(state)) {
            case MAINTENANCE -> fleet.sendToMaintenance(bike.id());
            case DISABLED -> fleet.deactivate(bike.id());
            case RESERVED -> fleet.markReserved(bike.id());
            default -> throw new IllegalArgumentException("Estado não suportado: " + state);
        }
        bikes.put(alias, bike);
    }

    @Dado("uma bicicleta Disponível de {int} % no mesmo hub")
    public void umaBicicletaNoMesmoHub(int battery) {
        available(lastHub, "E_BIKE", battery);
    }

    @Dado("o hub {string} com bicicletas Disponíveis de dois tipos")
    public void bicicletasDeDoisTipos(String hub) {
        available(hub, "ELECTRIC", 70);
        available(hub, "CARGO", 70);
    }

    @Quando("a Marta pesquisa as bicicletas do hub {string}")
    public void pesquisa(String hub) {
        api.consulto("/api/hubs/" + hubCode(hub) + "/vehicles");
    }

    @Quando("a Marta pesquisa as bicicletas do hub {string} do tipo {string}")
    public void pesquisaDoTipo(String hub, String type) {
        api.consulto("/api/hubs/" + hubCode(hub) + "/vehicles?type=" + type);
    }

    @Então("só vê a bicicleta de {int} %")
    public void soVeABicicletaDe(int battery) {
        assertThat(batteries()).containsExactly(battery);
    }

    @Então("a lista tem {int} bicicletas")
    public void aListaTem(int count) {
        assertThat(codes()).hasSize(count);
    }

    @Então("a bicicleta {string} não aparece na lista")
    public void naoAparece(String alias) {
        assertThat(codes()).isNotEmpty().doesNotContain(bikes.get(alias).code());
    }

    @Então("só vê bicicletas do tipo {string}")
    public void soVeDoTipo(String type) {
        List<String> types = api.lastResponse().jsonPath().getList("type", String.class);
        assertThat(types).isNotEmpty().containsOnly(type);
    }

    private VehicleView available(String hub, String type, int battery) {
        return HubFixtures.availableBike(fleet, events, hubCode(hub), type, battery);
    }

    private String hubCode(String hub) {
        lastHub = hub;
        return hubs.computeIfAbsent(hub, HubFixtures::uniqueHub);
    }

    private List<String> codes() {
        return api.lastResponse().jsonPath().getList("code", String.class);
    }

    private List<Integer> batteries() {
        return api.lastResponse().jsonPath().getList("batteryPercentage", Integer.class);
    }
}
