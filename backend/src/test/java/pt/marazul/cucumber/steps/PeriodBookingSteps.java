package pt.marazul.cucumber.steps;

import io.cucumber.java.Before;
import io.cucumber.java.pt.Dado;
import io.cucumber.java.pt.Então;
import io.cucumber.java.pt.Quando;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;
import pt.marazul.booking.application.ReservationRepository;
import pt.marazul.booking.domain.Reservation;
import pt.marazul.contract.api.ContractFacade;
import pt.marazul.contract.api.ContractView;
import pt.marazul.cucumber.MutableClock;
import pt.marazul.fleet.api.FleetApi;
import pt.marazul.identity.application.CodeHasher;
import pt.marazul.identity.application.GuestDirectory;
import pt.marazul.identity.application.GuestLoginService;
import pt.marazul.identity.domain.Guest;
import pt.marazul.identity.domain.Stay;
import pt.marazul.shared.infrastructure.ClockConfiguration;
import pt.marazul.support.FleetFixtures;
import pt.marazul.support.RecordingPaymentGateway;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

public class PeriodBookingSteps {
    private static final Instant TODAY_AT_NINE = Instant.parse("2026-12-01T09:00:00Z");
    private static final String PAYMENT_METHOD = "tok_visa";
    private static final AtomicInteger ORIGINS = new AtomicInteger();

    private final ApiSteps api;
    private final GuestLoginSteps martaSession;
    private final MutableClock clock;
    private final GuestDirectory directory;
    private final GuestLoginService guestLogin;
    private final CodeHasher hasher;
    private final FleetApi fleet;
    private final ContractFacade contract;
    private final ReservationRepository reservations;
    private final RecordingPaymentGateway payments;
    private final Map<String, UUID> bikes = new HashMap<>();
    private String pedroToken;
    private UUID pedroReservationId;
    private UUID martaReservationId;

    public PeriodBookingSteps(ApiSteps api, GuestLoginSteps martaSession, MutableClock clock, GuestDirectory directory,
                        GuestLoginService guestLogin, CodeHasher hasher, FleetApi fleet, ContractFacade contract,
                        ReservationRepository reservations, RecordingPaymentGateway payments) {
        this.api = api;
        this.martaSession = martaSession;
        this.clock = clock;
        this.directory = directory;
        this.guestLogin = guestLogin;
        this.hasher = hasher;
        this.fleet = fleet;
        this.contract = contract;
        this.reservations = reservations;
        this.payments = payments;
    }

    @Before("@US-E6-03")
    public void fixTheClock() {
        clock.set(TODAY_AT_NINE);
    }

    @Dado("que o Pedro está autenticado como hóspede")
    public void oPedroEstaAutenticado() {
        pedroToken = newGuestToken("Pedro", LocalDate.of(1988, 7, 2));
    }

    public String pedroToken() {
        return pedroToken;
    }

    @Dado("a bicicleta {string} com uma reserva da Marta para amanhã às {int}h{int} e duração máxima de {int} minutos")
    public void aBicicletaComUmaReservaDaMarta(String alias, int hour, int minute, int maxMinutes) {
        ContractView terms = contract.current();
        assertThat(terms.maxDuration()).isEqualTo(Duration.ofMinutes(maxMinutes));
        reservations.insert(Reservation.scheduled(UUID.randomUUID(), bike(alias), "marta-" + UUID.randomUUID(),
                tomorrowAt(hour, minute), terms.pickupWindow(), terms.maxDuration(), terms.depositCents(), terms.version()));
    }

    @Dado("que a estadia da Marta termina amanhã às {int}h{int}")
    public void aEstadiaDaMartaTermina(int hour, int minute) {
        UUID guestId = guestLogin.session(martaSession.token()).orElseThrow().guestId();
        Guest guest = directory.findGuest(guestId).orElseThrow();
        Stay stay = directory.findStay(guest.stayId()).orElseThrow();
        directory.save(new Stay(stay.id(), stay.externalRef(), stay.checkIn(), tomorrowAt(hour, minute)));
    }

    @Dado("que a Marta tem uma reserva confirmada da bicicleta {string} que ainda não começou")
    public void aMartaTemUmaReservaConfirmada(String alias) {
        Response created = reserve(martaSession.token(), alias, tomorrowAt(10, 0));
        assertThat(created.statusCode()).as(created.asPrettyString()).isEqualTo(201);
        martaReservationId = UUID.fromString(created.jsonPath().getString("id"));
    }

    @Dado("que a Marta tem uma reserva da bicicleta {string} com a janela de levantamento aberta")
    public void aMartaTemUmaReservaComAJanelaAberta(String alias) {
        ContractView terms = contract.current();
        martaReservationId = UUID.randomUUID();
        reservations.insert(Reservation.scheduled(martaReservationId, bike(alias), martaGuestId(),
                clock.instant().minus(Duration.ofMinutes(1)), terms.pickupWindow(), terms.maxDuration(),
                terms.depositCents(), terms.version()).withAuthorization("sim_janela_" + martaReservationId));
    }

    @Dado("que a Marta já desbloqueou a bicicleta")
    public void aMartaJaDesbloqueou() {
        String body = "{\"reservationId\":\"%s\",\"guestId\":\"%s\"}".formatted(martaReservationId, martaGuestId());
        Response unlocked = authenticated(martaSession.token(), body).post("/api/trips");
        assertThat(unlocked.statusCode()).as(unlocked.asPrettyString()).isEqualTo(201);
    }

    private String martaGuestId() {
        return guestLogin.session(martaSession.token()).orElseThrow().guestId().toString();
    }

    @Dado("que o Pedro tem uma reserva confirmada da bicicleta {string}")
    public void oPedroTemUmaReservaConfirmada(String alias) {
        String token = newGuestToken("Pedro", LocalDate.of(1988, 7, 2));
        Response created = reserve(token, alias, tomorrowAt(10, 0));
        assertThat(created.statusCode()).as(created.asPrettyString()).isEqualTo(201);
        pedroReservationId = UUID.fromString(created.jsonPath().getString("id"));
    }

    @Quando("o Pedro reserva a bicicleta {string} para amanhã às {int}h{int}")
    public void oPedroReserva(String alias, int hour, int minute) {
        api.respondWith(reserve(pedroToken, alias, tomorrowAt(hour, minute)));
    }

    @Quando("a Marta reserva a bicicleta {string} para amanhã às {int}h{int}")
    public void aMartaReserva(String alias, int hour, int minute) {
        api.respondWith(reserve(martaSession.token(), alias, tomorrowAt(hour, minute)));
    }

    @Quando("a Marta cancela a reserva")
    public void aMartaCancela() {
        api.respondWith(cancel(martaSession.token(), martaReservationId));
    }

    @Quando("a Marta cancela a reserva do Pedro")
    public void aMartaCancelaADoPedro() {
        api.respondWith(cancel(martaSession.token(), pedroReservationId));
    }

    @Então("a caução da reserva fica libertada")
    public void aCaucaoFicaLibertada() {
        String authorization = reservations.findById(martaReservationId).orElseThrow().paymentAuthorizationId();
        assertThat(authorization).isNotNull();
        assertThat(payments.released()).contains(authorization);
    }

    private UUID bike(String alias) {
        return bikes.computeIfAbsent(alias, name -> FleetFixtures.activeVehicle(fleet).id());
    }

    private Instant tomorrowAt(int hour, int minute) {
        LocalDate tomorrow = clock.instant().atZone(ClockConfiguration.OPERATING_ZONE).toLocalDate().plusDays(1);
        return tomorrow.atTime(LocalTime.of(hour, minute)).atZone(ClockConfiguration.OPERATING_ZONE).toInstant();
    }

    private Response reserve(String token, String alias, Instant startsAt) {
        String body = "{\"vehicleId\":\"%s\",\"startsAt\":\"%s\",\"paymentMethod\":\"%s\"}"
                .formatted(bike(alias), startsAt, PAYMENT_METHOD);
        return authenticated(token, body).post("/api/bookings");
    }

    private Response cancel(String token, UUID reservationId) {
        return authenticated(token, null).delete("/api/bookings/" + reservationId);
    }

    private RequestSpecification authenticated(String token, String body) {
        Response csrf = given().get("/api/auth/csrf");
        RequestSpecification request = given().cookies(csrf.getCookies())
                .header(csrf.jsonPath().getString("headerName"), csrf.jsonPath().getString("token"))
                .header("Authorization", "Bearer " + token)
                .contentType(ContentType.JSON).accept(ContentType.JSON);
        return body == null ? request : request.body(body);
    }

    private String newGuestToken(String name, LocalDate birthDate) {
        Instant now = clock.instant();
        Stay stay = new Stay(UUID.randomUUID(), "ref-" + UUID.randomUUID(), now.minus(Duration.ofDays(1)), now.plus(Duration.ofDays(7)));
        directory.save(stay);
        String code = "CODE-" + UUID.randomUUID();
        directory.save(new Guest(UUID.randomUUID(), stay.id(), name.toLowerCase() + "-" + UUID.randomUUID(), name, birthDate,
                hasher.hash(code), null, null));
        Response csrf = given().get("/api/auth/csrf");
        Response login = given().cookies(csrf.getCookies())
                .header(csrf.jsonPath().getString("headerName"), csrf.jsonPath().getString("token"))
                .header("X-Forwarded-For", "203.0.113." + ORIGINS.incrementAndGet())
                .contentType(ContentType.JSON).accept(ContentType.JSON)
                .body("{\"code\":\"" + code + "\"}").post("/api/auth/guest");
        assertThat(login.statusCode()).as(login.asPrettyString()).isEqualTo(200);
        return login.jsonPath().getString("token");
    }
}
