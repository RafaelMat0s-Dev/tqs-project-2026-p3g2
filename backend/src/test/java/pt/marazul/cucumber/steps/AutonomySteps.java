package pt.marazul.cucumber.steps;

import io.cucumber.java.pt.Dado;
import io.cucumber.java.pt.Então;
import io.cucumber.java.pt.Quando;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import org.springframework.context.ApplicationEventPublisher;
import pt.marazul.cucumber.MutableClock;
import pt.marazul.fleet.api.FleetApi;
import pt.marazul.identity.application.CodeHasher;
import pt.marazul.identity.application.GuestDirectory;
import pt.marazul.identity.domain.Guest;
import pt.marazul.identity.domain.Stay;
import pt.marazul.network.application.SegmentService;
import pt.marazul.network.domain.Segment;
import pt.marazul.support.HubFixtures;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

public class AutonomySteps {
    private static final AtomicInteger ORIGINS = new AtomicInteger();

    private final ApiSteps api;
    private final MutableClock clock;
    private final GuestDirectory directory;
    private final CodeHasher hasher;
    private final SegmentService segments;
    private final FleetApi fleet;
    private final ApplicationEventPublisher events;
    private final Map<String, String> locations = new HashMap<>();

    public AutonomySteps(ApiSteps api, MutableClock clock, GuestDirectory directory, CodeHasher hasher,
                         SegmentService segmentService, FleetApi fleet, ApplicationEventPublisher events) {
        this.api = api;
        this.clock = clock;
        this.directory = directory;
        this.hasher = hasher;
        this.segments = segmentService;
        this.fleet = fleet;
        this.events = events;
    }

    @Dado("que o Duarte está autenticado como hóspede")
    public void oDuarteEstaAutenticadoComoHospede() {
        Instant now = clock.instant();
        String code = "CODE-" + UUID.randomUUID();
        Stay stay = new Stay(UUID.randomUUID(), "ref-" + UUID.randomUUID(), now.minusSeconds(86400), now.plusSeconds(7 * 86400L));
        directory.save(stay);
        directory.save(new Guest(UUID.randomUUID(), stay.id(), "duarte", "Duarte", LocalDate.of(2010, 3, 5),
                hasher.hash(code), null, null));
        Response csrf = given().get("/api/auth/csrf");
        Response login = given().cookies(csrf.getCookies())
                .header(csrf.jsonPath().getString("headerName"), csrf.jsonPath().getString("token"))
                .contentType(ContentType.JSON).accept(ContentType.JSON)
                .header("X-Forwarded-For", "203.0.113." + ORIGINS.incrementAndGet())
                .body("{\"code\":\"" + code + "\"}").post("/api/auth/guest");
        assertThat(login.statusCode()).as(login.asPrettyString()).isEqualTo(200);
        api.autenticarComoHospede(login.jsonPath().getString("token"));
    }

    @Dado("o hub {string} tem as bicicletas Disponíveis de {int} % e de {int} %")
    public void oHubTemDuasBicicletas(String hub, int first, int second) {
        HubFixtures.availableBike(fleet, events, code(hub), "E_BIKE", first);
        HubFixtures.availableBike(fleet, events, code(hub), "E_BIKE", second);
    }

    @Dado("o hub {string} tem uma bicicleta Disponível de {int} %")
    public void oHubTemUmaBicicleta(String hub, int battery) {
        HubFixtures.availableBike(fleet, events, code(hub), "E_BIKE", battery);
    }

    @Dado("o troço do {string} para a {string} com {int} m de distância, {int} m de subida e {int} m de descida")
    public void oTrocoEmMetros(String from, String to, int distance, int climb, int descent) {
        segments.register(new Segment(code(from), code(to), distance, climb, descent));
    }

    @Quando("o Duarte pesquisa as bicicletas do hub {string} com destino {string}")
    public void pesquisaComDestino(String hub, String destination) {
        api.consulto("/api/hubs/" + code(hub) + "/vehicles?destino=" + code(destination));
    }

    @Quando("o Duarte consulta o percurso do hub {string} para o destino {string}")
    public void consultaOPercurso(String hub, String destination) {
        api.consulto("/api/hubs/" + code(hub) + "/percurso?destino=" + code(destination));
    }

    @Então("o consumo do percurso é de {} pp")
    public void oConsumoDoPercursoE(String consumption) {
        assertThat(new BigDecimal(api.lastResponse().jsonPath().getString("consumptionPp")))
                .isEqualByComparingTo(new BigDecimal(consumption.replace(',', '.')));
    }

    private String code(String name) {
        return locations.computeIfAbsent(name, HubFixtures::uniqueHub);
    }
}
