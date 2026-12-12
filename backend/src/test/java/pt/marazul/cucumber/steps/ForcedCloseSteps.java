package pt.marazul.cucumber.steps;

import io.cucumber.java.pt.Dado;
import io.cucumber.java.pt.Então;
import io.cucumber.java.pt.Quando;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;
import org.springframework.jdbc.core.JdbcTemplate;
import pt.marazul.fleet.api.FleetApi;
import pt.marazul.fleet.api.VehicleView;
import pt.marazul.identity.api.IdentityController;
import pt.marazul.support.TripJourneys;

import java.util.Map;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

/** US-E8-03: fecho forçado pelo coordenador e manutenção no fim da viagem. */
public class ForcedCloseSteps {
    private static final Map<String, VehicleView.Status> STATES = Map.of(
            "Disponível", VehicleView.Status.AVAILABLE,
            "Em uso", VehicleView.Status.IN_USE,
            "Manutenção", VehicleView.Status.MAINTENANCE);

    private final ApiSteps api;
    private final AuthSteps auth;
    private final ReturnSteps returns;
    private final FleetApi fleet;
    private final JdbcTemplate jdbc;

    public ForcedCloseSteps(ApiSteps api, AuthSteps auth, ReturnSteps returns, FleetApi fleet, JdbcTemplate jdbc) {
        this.api = api;
        this.auth = auth;
        this.returns = returns;
        this.fleet = fleet;
        this.jdbc = jdbc;
    }

    @Dado("que a bicicleta da/do {word} tem um bilhete aberto")
    public void aBicicletaTemUmBilheteAberto(String name) {
        String code = bikeOf(name).code();
        String body = "{\"vehicleCode\":\"%s\",\"severity\":\"NORMAL\",\"description\":\"Viagem abandonada\"}"
                .formatted(code);
        Response opened = asCoordinator().contentType(ContentType.JSON).accept(ContentType.JSON).body(body)
                .post("/api/tickets");
        assertThat(opened.statusCode()).as(opened.asPrettyString()).isEqualTo(201);
    }

    @Quando("o Rui faz o fecho forçado da viagem da/do {word}")
    public void oRuiFazOFechoForcado(String name) {
        api.respondWith(asCoordinator().accept(ContentType.JSON)
                .post("/api/trips/{id}/forced-close", returns.traveller(name).tripId()));
    }

    @Quando("a/o {word} tenta fazer o fecho forçado da sua viagem")
    public void tentaFazerOFechoForcado(String name) {
        ReturnSteps.Traveller traveller = returns.traveller(name);
        api.respondWith(TripJourneys.withCsrf().header("Authorization", "Bearer " + traveller.guest().token())
                .post("/api/trips/{id}/forced-close", traveller.tripId()));
    }

    @Então("a viagem da/do {word} fica {string}")
    public void aViagemFica(String name, String state) {
        assertThat(state).isEqualTo("Encerrada");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM trip_return WHERE trip_id = ?", Integer.class,
                UUID.fromString(returns.traveller(name).tripId()))).isEqualTo(1);
    }

    @Então("a bicicleta da/do {word} fica {string}")
    public void aBicicletaFica(String name, String state) {
        assertThat(STATES).containsKey(state);
        assertThat(bikeOf(name).status()).isEqualTo(STATES.get(state));
    }

    private VehicleView bikeOf(String name) {
        return fleet.findById(returns.traveller(name).vehicleId()).orElseThrow();
    }

    private RequestSpecification asCoordinator() {
        if (auth.sessionCookie() == null) {
            auth.coordinator();
        }
        return given().cookie("XSRF-TOKEN", auth.csrfCookie()).header(auth.csrfHeaderName(), auth.csrfToken())
                .cookie(IdentityController.AUTH_COOKIE, auth.sessionCookie());
    }
}
