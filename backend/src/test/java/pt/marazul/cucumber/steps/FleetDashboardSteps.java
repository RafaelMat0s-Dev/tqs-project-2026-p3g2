package pt.marazul.cucumber.steps;

import io.cucumber.java.pt.Dado;
import io.cucumber.java.pt.Então;
import io.cucumber.java.pt.Quando;
import org.springframework.context.ApplicationEventPublisher;
import pt.marazul.contract.api.ContractFacade;
import pt.marazul.fleet.api.FleetApi;
import pt.marazul.fleet.api.VehicleView;
import pt.marazul.support.HubFixtures;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

public class FleetDashboardSteps {
    private static final List<String> HUB_NAMES = List.of("Hotel Alvina Mar", "Praia da Ribeira", "São Brás",
            "Marina do Porto", "Miradouro da Serra", "Vila Velha");

    private final ApiSteps api;
    private final FleetApi fleet;
    private final ApplicationEventPublisher events;
    private final ContractFacade contract;
    private final List<VehicleView> created = new ArrayList<>();

    public FleetDashboardSteps(ApiSteps api, FleetApi fleet, ApplicationEventPublisher events,
                               ContractFacade contract) {
        this.api = api;
        this.fleet = fleet;
        this.events = events;
        this.contract = contract;
    }

    @Dado("{int} bicicletas distribuídas por {int} hubs")
    public void bicicletasDistribuidas(int bikes, int hubCount) {
        List<String> hubs = HUB_NAMES.subList(0, hubCount).stream().map(HubFixtures::uniqueHub).toList();
        for (int i = 0; i < bikes; i++) {
            VehicleView bike = HubFixtures.availableBike(fleet, events, hubs.get(i % hubCount), "E_BIKE", 20 + i);
            created.add(switch (i % 4) {
                case 1 -> fleet.markReserved(bike.id());
                case 2 -> fleet.sendToMaintenance(bike.id());
                case 3 -> fleet.deactivate(bike.id());
                default -> bike;
            });
        }
    }

    @Dado("que o contrato em vigor tem o mínimo de bateria de {int} %")
    public void oContratoTemOMinimoDe(int minimum) {
        assertThat(contract.current().minimumBatteryPercentage()).isEqualTo(minimum);
    }

    @Dado("bicicletas com {int} % e {int} % de bateria")
    public void bicicletasCom(int first, int second) {
        String hub = HubFixtures.uniqueHub("Hotel Alvina Mar");
        created.add(HubFixtures.availableBike(fleet, events, hub, "E_BIKE", first));
        created.add(HubFixtures.availableBike(fleet, events, hub, "E_BIKE", second));
    }

    @Quando("o Rui filtra a frota por bateria baixa")
    public void filtraPorBateriaBaixa() {
        api.consulto("/api/vehicles?lowBattery=true");
    }

    @Então("cada uma das {int} bicicletas aparece com o seu estado, a sua bateria e o seu hub")
    public void cadaUmaApareceComEstadoBateriaEHub(int count) {
        Map<String, Map<String, Object>> listed = listedById();
        assertThat(created).hasSize(count);
        assertThat(created.stream().map(VehicleView::baseHubCode).distinct()).hasSize(HUB_NAMES.size());
        for (VehicleView bike : created) {
            Map<String, Object> row = listed.get(bike.id().toString());
            assertThat(row).as("bicicleta %s no painel", bike.code()).isNotNull();
            assertThat(row).containsEntry("code", bike.code())
                    .containsEntry("status", bike.status().name())
                    .containsEntry("batteryPercentage", bike.batteryPercentage())
                    .containsEntry("baseHubCode", bike.baseHubCode());
        }
    }

    @Então("das bicicletas com {int} % e {int} % só vê a de {int} %")
    public void soVeADe(int first, int second, int expected) {
        Map<String, Map<String, Object>> listed = listedById();
        List<Integer> shown = created.stream().filter(bike -> listed.containsKey(bike.id().toString()))
                .map(VehicleView::batteryPercentage).toList();
        assertThat(created).extracting(VehicleView::batteryPercentage).containsExactly(first, second);
        assertThat(shown).containsExactly(expected);
        assertThat(listed.values()).allSatisfy(row ->
                assertThat((Integer) row.get("batteryPercentage"))
                        .isLessThan(contract.current().minimumBatteryPercentage()));
    }

    @Então("o limiar de bateria baixa é {int} %")
    public void oLimiarE(int expected) {
        assertThat(api.lastResponse().jsonPath().getInt("minimumBatteryPercentage")).isEqualTo(expected);
    }

    private Map<String, Map<String, Object>> listedById() {
        List<Map<String, Object>> rows = api.lastResponse().jsonPath().getList("$");
        return rows.stream().collect(Collectors.toMap(row -> (String) row.get("id"), row -> row));
    }
}
