package pt.marazul.cucumber.steps;

import io.cucumber.java.pt.Dado;
import io.cucumber.java.pt.Então;
import io.cucumber.java.pt.Quando;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import org.springframework.jdbc.core.JdbcTemplate;
import pt.marazul.cucumber.MutableClock;
import pt.marazul.identity.api.IdentityController;
import pt.marazul.identity.application.StaffAccountService;
import pt.marazul.identity.domain.StaffRole;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

public class StayImportSteps {
    private static final String PASSWORD = "uma-palavra-passe-segura";
    private static final AtomicInteger ORIGINS = new AtomicInteger();
    private static final Instant STAY_CLOCK = Instant.parse("2026-12-02T12:00:00Z");
    private static final String FILE_PREFIX = "MAR-2026-";
    private static final String CHECK_IN = "2026-12-01T15:00:00Z";
    private static final String CHECK_OUT = "2026-12-05T11:00:00Z";
    private static final String NEW_CHECK_OUT = "2026-12-07T11:00:00Z";
    private static final String BEFORE_CHECK_IN = "2026-11-30T11:00:00Z";
    private static final int OCCUPANTS_IN_FILE = 74;

    private final ApiSteps api;
    private final MutableClock clock;
    private final JdbcTemplate jdbc;
    private final StaffAccountService accounts;
    private final String prefix = "T" + UUID.randomUUID().toString().substring(0, 8) + "-";
    private final String origin = "203.0.113." + (1 + ORIGINS.incrementAndGet() % 250);

    private String sessionCookie;
    private Response importResponse;
    private String martaToken;
    private String otherAdultToken;
    private String duarteId;

    public StayImportSteps(ApiSteps api, MutableClock clock, JdbcTemplate jdbc, StaffAccountService accounts) {
        this.api = api;
        this.clock = clock;
        this.jdbc = jdbc;
        this.accounts = accounts;
    }

    @Dado("que a Sofia está autenticada como administradora")
    public void aSofiaEstaAutenticada() {
        clock.set(STAY_CLOCK);
        String email = "sofia-" + UUID.randomUUID() + "@marazul.test";
        accounts.create(email, "Sofia", PASSWORD, StaffRole.ADMINISTRATOR);
        Response csrf = given().get("/api/auth/csrf");
        Response login = given().cookies(csrf.getCookies()).header(csrfHeader(csrf), csrfToken(csrf))
                .contentType(ContentType.JSON).accept(ContentType.JSON)
                .body("{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}").post("/api/auth/login");
        assertThat(login.statusCode()).as(login.asPrettyString()).isEqualTo(200);
        sessionCookie = login.getCookie(IdentityController.AUTH_COOKIE);
        assertThat(sessionCookie).isNotBlank();
    }

    @Quando("a Sofia importa um ficheiro válido com 37 estadias")
    public void aSofiaImportaOFicheiroValido() {
        importFile(load("estadias-37.json"));
    }

    @Quando("a Sofia importa um ficheiro com 36 estadias válidas e 1 inválida")
    public void aSofiaImportaComUmaInvalida() {
        String file = load("estadias-37.json");
        int lastCheckOut = file.lastIndexOf("\"checkOut\": \"");
        int valueStart = lastCheckOut + "\"checkOut\": \"".length();
        int valueEnd = file.indexOf('"', valueStart);
        importFile(file.substring(0, valueStart) + BEFORE_CHECK_IN + file.substring(valueEnd));
    }

    @Dado("uma estadia da Marta já importada com a referência externa {string}")
    public void umaEstadiaDaMartaJaImportada(String externalRef) {
        importFile(stayJson(real(externalRef), CHECK_OUT, occupantJson("marta", "Marta", "1990-04-12")));
        assertThat(importResponse.statusCode()).as(importResponse.asPrettyString()).isEqualTo(200);
    }

    @Quando("a Sofia importa a estadia {string} com outro check-out")
    public void aSofiaImportaComOutroCheckOut(String externalRef) {
        importFile(stayJson(real(externalRef), NEW_CHECK_OUT, occupantJson("marta", "Marta", "1990-04-12")));
    }

    @Quando("a Sofia importa um ficheiro em que a estadia {string} tem o check-out antes do check-in")
    public void aSofiaImportaComCheckOutAntes(String externalRef) {
        String valid = stayObject(real("RES-2026-0149"), CHECK_OUT, occupantJson("rui", "Rui", "1982-02-01"));
        String invalid = stayObject(real(externalRef), BEFORE_CHECK_IN, occupantJson("ana", "Ana", "1993-02-10"));
        importFile("{\"stays\":[" + valid + "," + invalid + "]}");
    }

    @Então("cada ocupante tem um código pessoal único")
    public void cadaOcupanteTemUmCodigoUnico() {
        assertThat(importResponse.statusCode()).isEqualTo(200);
        List<String> codes = importResponse.jsonPath().getList("codes.code");
        assertThat(codes).hasSize(OCCUPANTS_IN_FILE).doesNotContainNull();
        assertThat(new HashSet<>(codes)).hasSameSizeAs(codes);
    }

    @Então("nenhum código pessoal está guardado em claro")
    public void nenhumCodigoEstaEmClaro() {
        List<String> codes = importResponse.jsonPath().getList("codes.code");
        assertThat(codes).isNotEmpty();
        List<Map<String, Object>> rows = jdbc.queryForList("select g.* from identity_guest g "
                + "join identity_stay s on s.id = g.stay_id where s.external_ref like ?", prefix + "%");
        assertThat(rows).hasSize(codes.size());
        for (Map<String, Object> row : rows) {
            for (Object value : row.values()) {
                String stored = String.valueOf(value);
                assertThat(codes).doesNotContain(stored);
                assertThat(codes.stream().map(c -> c.replace("-", "").toUpperCase(Locale.ROOT))).doesNotContain(stored);
            }
        }
    }

    @Então("existe uma só estadia com a referência externa {string}")
    public void existeUmaSoEstadia(String externalRef) {
        assertThat(countStays(real(externalRef))).isEqualTo(1);
    }

    @Então("essa estadia tem o novo check-out")
    public void essaEstadiaTemONovoCheckOut() {
        Timestamp checkOut = jdbc.queryForObject("select check_out from identity_stay where external_ref like ?",
                Timestamp.class, prefix + "%");
        assertThat(checkOut.toInstant()).isEqualTo(Instant.parse(NEW_CHECK_OUT));
    }

    @Então("o erro indica a estadia {string}")
    public void oErroIndicaAEstadia(String externalRef) {
        List<Map<String, Object>> errors = importResponse.jsonPath().getList("errors");
        assertThat(errors).anySatisfy(error -> assertThat(error.get("externalRef")).isEqualTo(real(externalRef)));
    }

    @Então("não fica nenhuma estadia importada")
    public void naoFicaNenhumaEstadia() {
        assertThat(countStays(prefix + "%")).isZero();
    }

    @Dado("o Duarte, de 16 anos, na estadia da Marta")
    public void oDuarteNaEstadiaDaMarta() {
        Response imported = postStays(stayJson(prefix + "A", CHECK_OUT, occupantJson("marta", "Marta", "1990-04-12"),
                occupantJson("duarte", "Duarte", "2010-11-01")));
        martaToken = guestLogin(imported, "marta");
        duarteId = given().accept(ContentType.JSON).header("Authorization", "Bearer " + martaToken)
                .get("/api/guests/me/stay").jsonPath().getString("occupants.find { it.name == 'Duarte' }.id");
        assertThat(duarteId).isNotBlank();
    }

    @Dado("um adulto de outra estadia")
    public void umAdultoDeOutraEstadia() {
        Response imported = postStays(stayJson(prefix + "B", CHECK_OUT, occupantJson("pedro", "Pedro", "1980-01-01")));
        otherAdultToken = guestLogin(imported, "pedro");
    }

    @Quando("a Marta regista a autorização para o Duarte reservar")
    public void aMartaAutoriza() {
        api.respondWith(authorize(martaToken));
    }

    @Quando("esse adulto regista a autorização para o Duarte reservar")
    public void oAdultoAutoriza() {
        api.respondWith(authorize(otherAdultToken));
    }

    @Então("a autorização do Duarte fica válida")
    public void aAutorizacaoFicaValida() {
        assertThat(duarteAuthorized()).isTrue();
    }

    @Então("a autorização do Duarte não fica registada")
    public void aAutorizacaoNaoFicaRegistada() {
        assertThat(duarteAuthorized()).isFalse();
        Integer authorized = jdbc.queryForObject("select count(*) from identity_guest where id = ?::uuid "
                + "and authorized_by is not null", Integer.class, duarteId);
        assertThat(authorized).isZero();
    }

    private boolean duarteAuthorized() {
        Response stay = given().accept(ContentType.JSON).header("Authorization", "Bearer " + martaToken)
                .get("/api/guests/me/stay");
        assertThat(stay.statusCode()).as(stay.asPrettyString()).isEqualTo(200);
        return stay.jsonPath().getBoolean("occupants.find { it.name == 'Duarte' }.authorized");
    }

    private Response authorize(String token) {
        Response csrf = given().get("/api/auth/csrf");
        return given().cookies(csrf.getCookies())
                .header(csrf.jsonPath().getString("headerName"), csrf.jsonPath().getString("token"))
                .accept(ContentType.JSON).header("Authorization", "Bearer " + token)
                .post("/api/guests/" + duarteId + "/authorization");
    }

    private String guestLogin(Response imported, String ref) {
        assertThat(imported.statusCode()).as(imported.asPrettyString()).isEqualTo(200);
        String code = imported.jsonPath().getString("codes.find { it.ref == '" + ref + "' }.code");
        Response csrf = given().get("/api/auth/csrf");
        Response login = given().cookies(csrf.getCookies()).header(csrfHeader(csrf), csrfToken(csrf))
                .contentType(ContentType.JSON).accept(ContentType.JSON).header("X-Forwarded-For", origin)
                .body("{\"code\":\"" + code + "\"}").post("/api/auth/guest");
        assertThat(login.statusCode()).as(login.asPrettyString()).isEqualTo(200);
        return login.jsonPath().getString("token");
    }

    private void importFile(String body) {
        importResponse = postStays(body);
        api.respondWith(importResponse);
    }

    private Response postStays(String body) {
        Response csrf = given().cookie(IdentityController.AUTH_COOKIE, sessionCookie).get("/api/auth/csrf");
        return given().cookies(csrf.getCookies()).cookie(IdentityController.AUTH_COOKIE, sessionCookie)
                .header(csrfHeader(csrf), csrfToken(csrf))
                .contentType(ContentType.JSON).accept(ContentType.JSON).body(body).post("/api/stays");
    }

    private static String csrfHeader(Response csrf) {
        return csrf.jsonPath().getString("headerName");
    }

    private static String csrfToken(Response csrf) {
        return csrf.jsonPath().getString("token");
    }

    private static String stayObject(String externalRef, String checkOut, String... occupants) {
        return "{\"externalRef\":\"" + externalRef + "\",\"checkIn\":\"" + CHECK_IN + "\",\"checkOut\":\""
                + checkOut + "\",\"occupants\":[" + String.join(",", occupants) + "]}";
    }

    private static String stayJson(String externalRef, String checkOut, String... occupants) {
        return "{\"stays\":[" + stayObject(externalRef, checkOut, occupants) + "]}";
    }

    private static String occupantJson(String ref, String name, String birthDate) {
        return "{\"ref\":\"" + ref + "\",\"name\":\"" + name + "\",\"birthDate\":\"" + birthDate + "\"}";
    }

    private String real(String externalRef) {
        return externalRef.replace("RES-2026-", prefix).replace(FILE_PREFIX, prefix);
    }

    private int countStays(String pattern) {
        Integer count = jdbc.queryForObject("select count(*) from identity_stay where external_ref like ?",
                Integer.class, pattern);
        return count == null ? 0 : count;
    }

    private String load(String name) {
        try (var in = getClass().getResourceAsStream("/stays/" + name)) {
            assertThat(in).as("ficheiro " + name).isNotNull();
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).replace(FILE_PREFIX, prefix);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
