package pt.marazul.cucumber.steps;

import io.cucumber.java.pt.Dado;
import io.cucumber.java.pt.Então;
import io.cucumber.java.pt.Quando;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import pt.marazul.cucumber.MutableClock;
import pt.marazul.fleet.api.FleetApi;
import pt.marazul.identity.api.IdentityController;
import pt.marazul.identity.application.CodeHasher;
import pt.marazul.identity.application.GuestDirectory;
import pt.marazul.identity.application.GuestLoginService;
import pt.marazul.identity.domain.Guest;
import pt.marazul.identity.domain.Stay;
import pt.marazul.network.application.LocationService;
import pt.marazul.network.domain.Location;
import pt.marazul.support.FleetFixtures;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

public class UsageRulesSteps {
    private static final AtomicInteger ORIGINS = new AtomicInteger(100);

    private final ApiSteps api;
    private final MutableClock clock;
    private final GuestDirectory directory;
    private final GuestLoginService guestLogin;
    private final CodeHasher hasher;
    private final FleetApi fleet;
    private final LocationService locations;

    private String existingBookingId;
    private String existingGuestToken;
    private String hubCode;

    public UsageRulesSteps(ApiSteps api, MutableClock clock, GuestDirectory directory, GuestLoginService guestLogin,
                           CodeHasher hasher, FleetApi fleet, LocationService locations) {
        this.api = api;
        this.clock = clock;
        this.directory = directory;
        this.guestLogin = guestLogin;
        this.hasher = hasher;
        this.fleet = fleet;
        this.locations = locations;
    }

    @Dado("que existe uma reserva confirmada com a duração máxima de {int} min")
    public void existeReservaConfirmada(int expectedMinutes) {
        clock.set(Instant.parse("2026-11-05T10:00:00Z"));
        existingGuestToken = newGuestToken("Marta");
        UUID bike = FleetFixtures.activeVehicle(fleet).id();
        Response created = createBooking(existingGuestToken, bike);
        assertThat(created.statusCode()).isEqualTo(201);
        existingBookingId = created.jsonPath().getString("id");
        long duration = Duration.between(
                Instant.parse(created.jsonPath().getString("startsAt")),
                Instant.parse(created.jsonPath().getString("endsAt"))).toMinutes();
        assertThat(duration).isEqualTo(expectedMinutes);
    }

    @Dado("um hub com {int} bicicletas estacionadas")
    public void hubComBicicletas(int parkedCount) {
        hubCode = "hub-us-" + UUID.randomUUID().toString().substring(0, 8);
        locations.register(Location.hub(hubCode, "Hub Costa", 32.65, -16.91, Math.max(12, parkedCount)));
        for (int i = 0; i < parkedCount; i++) {
            String code = "B-" + ThreadLocalRandom.current().nextInt(1000, 99999);
            fleet.activate(fleet.register(code, "E_BIKE", hubCode).id());
        }
    }

    @Dado("que foram feitas três alterações às regras de uso em novembro")
    public void tresAlteracoesEmNovembro() {
        Instant[] dates = {
                Instant.parse("2026-11-05T10:00:00Z"),
                Instant.parse("2026-11-12T10:00:00Z"),
                Instant.parse("2026-11-20T10:00:00Z")
        };
        int[] durations = {180, 150, 210};
        for (int i = 0; i < 3; i++) {
            clock.set(dates[i]);
            patch("/api/contract/usage-rules",
                    "{\"maxDurationMinutes\":" + durations[i] + ",\"minimumAge\":16,\"adultAge\":18}");
            api.aRespostaTemOEstado(201);
        }
    }

    @Quando("a Helena muda a duração máxima para {int} min")
    public void helenaMudaDuracaoMaxima(int minutes) {
        clock.set(Instant.parse("2026-11-10T10:00:00Z"));
        patch("/api/contract/usage-rules",
                "{\"maxDurationMinutes\":" + minutes + ",\"minimumAge\":16,\"adultAge\":18}");
    }

    @Quando("a Helena reduz a lotação desse hub para {int} docas")
    public void helenaReduzLotacao(int docks) {
        patch("/api/hubs/" + hubCode + "/capacity", "{\"docks\":" + docks + "}");
    }

    @Quando("a Helena consulta o histórico de versões do contrato")
    public void helenaConsultaHistorico() {
        api.consulto("/api/contract/versions");
    }

    @Então("essa reserva mantém os {int} min de duração")
    public void reservaMantemDuracao(int expectedMinutes) {
        Response response = given().header("Authorization", "Bearer " + existingGuestToken)
                .get("/api/bookings/" + existingBookingId);
        assertThat(response.statusCode()).isEqualTo(200);
        long duration = Duration.between(
                Instant.parse(response.jsonPath().getString("startsAt")),
                Instant.parse(response.jsonPath().getString("endsAt"))).toMinutes();
        assertThat(duration).isEqualTo(expectedMinutes);
    }

    @Então("as reservas criadas depois usam os {int} min de duração")
    public void reservasDepoisUsamDuracao(int expectedMinutes) {
        String pedroToken = newGuestToken("Pedro");
        UUID bike = FleetFixtures.activeVehicle(fleet).id();
        Response created = createBooking(pedroToken, bike);
        assertThat(created.statusCode()).isEqualTo(201);
        long duration = Duration.between(
                Instant.parse(created.jsonPath().getString("startsAt")),
                Instant.parse(created.jsonPath().getString("endsAt"))).toMinutes();
        assertThat(duration).isEqualTo(expectedMinutes);
    }

    @Então("vê cada versão com a data, o autor e os valores alterados")
    public void veHistoricoComDataAutorAlteracoes() {
        var json = api.lastResponse().jsonPath();
        List<Integer> versions = json.getList("version", Integer.class);
        assertThat(versions).hasSizeGreaterThanOrEqualTo(4);
        assertThat(json.getString("[0].author")).startsWith("helena-");
        assertThat(json.getString("[0].publishedAt")).isNotBlank();
        assertThat(json.getList("[0].changes.field", String.class)).contains("maxDurationMinutes");
    }

    private void patch(String path, String body) {
        Response csrf = given().get("/api/auth/csrf");
        Map<String, String> cookies = api.sessionCookie() == null
                ? Map.of()
                : Map.of(IdentityController.AUTH_COOKIE, api.sessionCookie());
        Response response = given().cookies(csrf.getCookies()).cookies(cookies)
                .header(csrf.jsonPath().getString("headerName"), csrf.jsonPath().getString("token"))
                .contentType(ContentType.JSON).accept(ContentType.JSON).body(body)
                .patch(path);
        api.respondWith(response);
    }

    private String newGuestToken(String name) {
        Instant now = clock.instant();
        Stay stay = new Stay(UUID.randomUUID(), "ref-" + UUID.randomUUID(),
                now.minus(Duration.ofDays(1)), now.plus(Duration.ofDays(14)));
        directory.save(stay);
        String code = "CODE-" + UUID.randomUUID();
        directory.save(new Guest(UUID.randomUUID(), stay.id(), name.toLowerCase() + "-" + UUID.randomUUID(), name,
                LocalDate.of(1990, 4, 12), hasher.hash(code), null, null));
        return guestLogin.login(code, "192.0.2." + ORIGINS.incrementAndGet()).token();
    }

    private Response createBooking(String token, UUID bikeId) {
        Response csrf = given().get("/api/auth/csrf");
        return given().cookies(csrf.getCookies())
                .header(csrf.jsonPath().getString("headerName"), csrf.jsonPath().getString("token"))
                .header("Authorization", "Bearer " + token)
                .contentType(ContentType.JSON).accept(ContentType.JSON)
                .body("{\"vehicleId\":\"" + bikeId + "\",\"paymentMethod\":\"tok_visa\"}")
                .post("/api/bookings");
    }
}
