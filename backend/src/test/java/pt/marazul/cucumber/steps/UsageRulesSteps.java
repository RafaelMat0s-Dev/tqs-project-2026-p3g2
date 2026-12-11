package pt.marazul.cucumber.steps;

import io.cucumber.datatable.DataTable;
import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.pt.Dado;
import io.cucumber.java.pt.Então;
import io.cucumber.java.pt.Quando;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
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
import java.util.Objects;
import java.util.UUID;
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
    private final ApplicationEventPublisher events;
    private final LocationService locations;
    private final JdbcTemplate jdbc;

    private Instant previousClock;
    private String existingBookingId;
    private String existingGuestToken;
    private String hubCode;

    public UsageRulesSteps(ApiSteps api, MutableClock clock, GuestDirectory directory, GuestLoginService guestLogin,
                           CodeHasher hasher, FleetApi fleet, ApplicationEventPublisher events,
                           LocationService locations, JdbcTemplate jdbc) {
        this.api = api;
        this.clock = clock;
        this.directory = directory;
        this.guestLogin = guestLogin;
        this.hasher = hasher;
        this.fleet = fleet;
        this.events = events;
        this.locations = locations;
        this.jdbc = jdbc;
    }

    @Before("@US-E2-02")
    public void prepareUsageRulesScenario() {
        previousClock = clock.instant();
        resetContractVersionsToV1();
    }

    @After("@US-E2-02")
    public void cleanupUsageRulesScenario() {
        resetContractVersionsToV1();
        if (previousClock != null) {
            clock.set(previousClock);
        }
    }

    private void resetContractVersionsToV1() {
        jdbc.execute("ALTER TABLE contract_version DISABLE TRIGGER contract_version_immutable");
        try {
            jdbc.update("DELETE FROM contract_version WHERE version > 1");
        } finally {
            jdbc.execute("ALTER TABLE contract_version ENABLE TRIGGER contract_version_immutable");
        }
    }

    @Dado("que existe uma reserva confirmada com a duração máxima de {int} min")
    public void existeReservaConfirmada(int expectedMinutes) {
        clock.set(Instant.parse("2026-11-05T10:00:00Z"));
        existingGuestToken = newGuestToken("Marta");
        UUID bike = FleetFixtures.availableVehicle(fleet, events, 80);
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
            registerParkedBike(hubCode);
        }
    }

    @Dado("que a Helena registou as seguintes alterações às regras de uso:")
    public void helenaRegistouAlteracoes(DataTable table) {
        for (Map<String, String> row : table.asMaps(String.class, String.class)) {
            clock.set(Instant.parse(row.get("data")));
            String body = "{\"maxDurationMinutes\":" + row.get("duracaoMaxima")
                    + ",\"minimumAge\":" + row.get("idadeMinima")
                    + ",\"adultAge\":" + row.get("idadeAdulta") + "}";
            patch("/api/contract/usage-rules", body);
            api.aRespostaTemOEstado(201);
        }
    }

    @Quando("a Helena muda a duração máxima para {int} min")
    public void helenaMudaDuracaoMaxima(int minutes) {
        clock.set(Instant.parse("2026-11-05T11:00:00Z"));
        patch("/api/contract/usage-rules",
                "{\"maxDurationMinutes\":" + minutes + ",\"minimumAge\":16,\"adultAge\":18}");
    }

    @Quando("a Helena define a idade mínima para {int} anos e a idade adulta para {int} anos")
    public void helenaDefineIdades(int minimumAge, int adultAge) {
        clock.set(Instant.parse("2026-11-05T11:00:00Z"));
        patch("/api/contract/usage-rules",
                "{\"maxDurationMinutes\":240,\"minimumAge\":" + minimumAge + ",\"adultAge\":" + adultAge + "}");
    }

    @Quando("a Helena reduz a lotação desse hub para {int} docas")
    public void helenaReduzLotacao(int docks) {
        patch("/api/hubs/" + hubCode + "/capacity", "{\"docks\":" + docks + "}");
    }

    @Quando("o Rui tenta mudar a duração máxima para {int} min")
    public void ruiTentaMudarDuracao(int minutes) {
        clock.set(Instant.parse("2026-11-05T11:00:00Z"));
        patch("/api/contract/usage-rules",
                "{\"maxDurationMinutes\":" + minutes + ",\"minimumAge\":16,\"adultAge\":18}");
    }

    @Quando("o Rui tenta reduzir a lotação desse hub para {int} docas")
    public void ruiTentaReduzirLotacao(int docks) {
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
        UUID bike = FleetFixtures.availableVehicle(fleet, events, 80);
        Response created = createBooking(pedroToken, bike);
        assertThat(created.statusCode()).isEqualTo(201);
        long duration = Duration.between(
                Instant.parse(created.jsonPath().getString("startsAt")),
                Instant.parse(created.jsonPath().getString("endsAt"))).toMinutes();
        assertThat(duration).isEqualTo(expectedMinutes);
    }

    @Então("o histórico mostra as seguintes versões publicadas pela Helena:")
    public void historicoMostraVersoes(DataTable table) {
        List<Map<String, Object>> versions = api.lastResponse().jsonPath().getList("$");
        assertThat(versions).hasSizeGreaterThanOrEqualTo(4);
        for (Map<String, String> expected : table.asMaps(String.class, String.class)) {
            Instant expectedDate = Instant.parse(expected.get("data"));
            Map<String, Object> versionEntry = versions.stream()
                    .filter(v -> v.get("publishedAt") != null
                            && Instant.parse(String.valueOf(v.get("publishedAt"))).equals(expectedDate))
                    .findFirst()
                    .orElseThrow(() -> new AssertionError("Versão não encontrada para " + expectedDate));
            assertThat(String.valueOf(versionEntry.get("author"))).startsWith("helena-");
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> changes = (List<Map<String, Object>>) versionEntry.get("changes");
            assertThat(changes).anySatisfy(change -> {
                assertThat(Objects.toString(change.get("field"), "")).isEqualTo(expected.get("campo"));
                assertThat(Objects.toString(change.get("previousValue"), "")).isEqualTo(expected.get("anterior"));
                assertThat(Objects.toString(change.get("newValue"), "")).isEqualTo(expected.get("novo"));
            });
        }
    }

    private void registerParkedBike(String targetHub) {
        for (int n = 10; n < 1000; n++) {
            String code = "B-" + n;
            if (fleet.findByCode(code).isEmpty()) {
                fleet.activate(fleet.register(code, "E_BIKE", targetHub).id());
                return;
            }
        }
        throw new IllegalStateException("sem código B-xx livre");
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
