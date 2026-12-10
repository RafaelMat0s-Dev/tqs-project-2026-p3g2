package pt.marazul.cucumber.steps;

import io.cucumber.java.pt.Dado;
import io.cucumber.java.pt.Então;
import io.cucumber.java.pt.Quando;
import org.springframework.context.ApplicationEventPublisher;
import pt.marazul.fleet.api.FleetApi;
import pt.marazul.fleet.api.VehicleView;
import pt.marazul.network.application.LocationService;
import pt.marazul.network.application.SegmentService;
import pt.marazul.network.domain.Location;
import pt.marazul.network.domain.Segment;
import pt.marazul.support.HubFixtures;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

public class RoundTripSteps {
    private static final BigDecimal METERS_PER_KM = BigDecimal.valueOf(1000);

    private final ApiSteps api;
    private final LocationService locations;
    private final SegmentService segments;
    private final FleetApi fleet;
    private final ApplicationEventPublisher events;
    private String hub;
    private String pointOfInterest;
    private VehicleView bike;

    public RoundTripSteps(ApiSteps api, LocationService locations, SegmentService segments, FleetApi fleet,
                          ApplicationEventPublisher events) {
        this.api = api;
        this.locations = locations;
        this.segments = segments;
        this.fleet = fleet;
        this.events = events;
    }

    @Dado("o hub {string}")
    public void oHub(String name) {
        hub = HubFixtures.uniqueHub(name);
        locations.register(Location.hub(hub, name, 32.65, -16.91, 20));
    }

    @Dado("o ponto de interesse {string}, sem hub de devolução, a {} km, com {int} m de subida e {int} m de descida")
    public void oPontoDeInteresse(String name, String km, int climb, int descent) {
        pointOfInterest = HubFixtures.uniqueHub(name);
        locations.register(Location.pointOfInterest(pointOfInterest, name, 32.85, -17.02));
        int meters = new BigDecimal(km.replace(',', '.')).multiply(METERS_PER_KM).intValueExact();
        segments.register(new Segment(hub, pointOfInterest, meters, climb, descent));
    }

    @Dado("uma bicicleta disponível no hub com {int} % de bateria")
    public void umaBicicletaDisponivelNoHub(int battery) {
        bike = HubFixtures.availableBike(fleet, events, hub, "E_BIKE", battery);
    }

    @Quando("a Marta procura veículos para o {string}")
    public void aMartaProcuraVeiculosPara(String name) {
        api.consulto("/api/hubs/" + hub + "/vehicles?destino=" + pointOfInterest);
    }

    @Então("a bicicleta consta na lista de veículos elegíveis")
    public void aBicicletaConsta() {
        assertThat(api.lastResponse().statusCode()).isEqualTo(200);
        assertThat(codes()).containsExactly(bike.code());
    }

    @Então("a bicicleta não consta na lista de veículos elegíveis")
    public void aBicicletaNaoConsta() {
        assertThat(api.lastResponse().statusCode()).isEqualTo(200);
        assertThat(codes()).doesNotContain(bike.code());
    }

    private List<String> codes() {
        return api.lastResponse().jsonPath().getList("code", String.class);
    }
}
