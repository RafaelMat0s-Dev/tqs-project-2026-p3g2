package pt.marazul.cucumber.steps;

import io.cucumber.java.pt.Dado;
import io.cucumber.java.pt.Então;
import io.cucumber.java.pt.Quando;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import org.springframework.context.ApplicationEventPublisher;
import pt.marazul.booking.application.ReservationRepository;
import pt.marazul.contract.api.ContractFacade;
import pt.marazul.cucumber.MutableClock;
import pt.marazul.fleet.api.FleetApi;
import pt.marazul.fleet.api.VehicleView;
import pt.marazul.identity.application.CodeHasher;
import pt.marazul.identity.application.GuestDirectory;
import pt.marazul.identity.domain.Guest;
import pt.marazul.identity.domain.Stay;
import pt.marazul.shared.infrastructure.ClockConfiguration;
import pt.marazul.support.HubFixtures;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

public class BookingSteps {
    private static final AtomicInteger ORIGINS = new AtomicInteger();
    private static final Instant PAST = Instant.parse("2026-12-01T12:00:00Z");

    private record Result(int status, String rule) { }

    private final ApiSteps api;
    private final FleetApi fleet;
    private final ApplicationEventPublisher events;
    private final ContractFacade contract;
    private final ReservationRepository reservations;
    private final GuestDirectory directory;
    private final CodeHasher hasher;
    private final MutableClock clock;
    private final Map<String, VehicleView> bikes = new HashMap<>();
    private final List<String> tokens = new ArrayList<>();
    private List<Result> results = List.of();
    private String hubCode;

    public BookingSteps(ApiSteps api, FleetApi fleet, ApplicationEventPublisher events,
                        ContractFacade contract, ReservationRepository reservations, GuestDirectory directory,
                        CodeHasher hasher, MutableClock clock) {
        this.api = api;
        this.fleet = fleet;
        this.events = events;
        this.contract = contract;
        this.reservations = reservations;
        this.directory = directory;
        this.hasher = hasher;
        this.clock = clock;
    }

    @Dado("a bicicleta {string} Disponível com {int} % de bateria no hub {string}")
    public void bikeAvailable(String alias, int battery, String hub) {
        hubCode = HubFixtures.uniqueHub(hub);
        VehicleView bike = HubFixtures.availableBike(fleet, events, hubCode, "E_BIKE", battery);
        bikes.put(alias, bike);
    }

    @Dado("a Marta já tem uma reserva confirmada")
    public void martaAlreadyBooked() {
        VehicleView other = HubFixtures.availableBike(fleet, events, HubFixtures.uniqueHub("Praia da Ribeira"), "E_BIKE", 80);
        Response response = book(api.guestToken(), other.id(), null);
        assertThat(response.statusCode()).as(response.asPrettyString()).isEqualTo(201);
    }

    @Dado("^um hóspede com (.+) (sem|com) autorização de um adulto da mesma estadia$")
    public void guestWithAge(String age, String authorization) {
        clock.set(PAST);
        LocalDate today = PAST.atZone(ClockConfiguration.OPERATING_ZONE).toLocalDate();
        LocalDate birth = "15 anos e 364 dias".equals(age)
                ? today.minusYears(16).plusDays(1)
                : today.minusYears(Integer.parseInt(age.substring(0, age.indexOf(' '))));
        Stay stay = new Stay(UUID.randomUUID(), "ref-" + UUID.randomUUID(), PAST.minusSeconds(86400), PAST.plusSeconds(7 * 86400L));
        directory.save(stay);
        Guest adult = new Guest(UUID.randomUUID(), stay.id(), "duarte", "Duarte", LocalDate.of(1980, 1, 1), hasher.hash("x-" + UUID.randomUUID()), null, null);
        directory.save(adult);
        Guest minor = new Guest(UUID.randomUUID(), stay.id(), "marta", "Marta", birth, hasher.hash("y-" + UUID.randomUUID()), null, null);
        Guest candidate = "com".equals(authorization) ? minor.authorizedBy(adult.id(), PAST) : minor;
        directory.save(candidate);
        tokens.add(login(candidate));
    }

    @Dado("{int} hóspedes com estadia ativa")
    public void activeGuests(int count) {
        Instant now = clock.instant();
        for (int i = 0; i < count; i++) {
            Stay stay = new Stay(UUID.randomUUID(), "ref-" + UUID.randomUUID(), now.minusSeconds(86400), now.plusSeconds(7 * 86400L));
            directory.save(stay);
            tokens.add(login(new Guest(UUID.randomUUID(), stay.id(), "g", "Hóspede", LocalDate.of(1990, 4, 12), hasher.hash("z-" + UUID.randomUUID()), null, null)));
        }
    }

    @Quando("a Marta reserva a bicicleta {string}")
    public void martaBooks(String alias) {
        api.respondWith(book(api.guestToken(), bikes.get(alias).id(), null));
    }

    @Quando("a Marta reserva a bicicleta {string} com um cartão que recusa a pré-autorização")
    public void martaBooksWithDeclinedCard(String alias) {
        api.respondWith(book(api.guestToken(), bikes.get(alias).id(), "tok_chargeDeclined"));
    }

    @Quando("esse hóspede reserva a bicicleta {string}")
    public void thatGuestBooks(String alias) {
        api.respondWith(book(tokens.getLast(), bikes.get(alias).id(), null));
    }

    @Quando("os {int} hóspedes reservam a bicicleta {string} ao mesmo tempo")
    public void guestsBookConcurrently(int count, String alias) throws Exception {
        UUID vehicleId = bikes.get(alias).id();
        CountDownLatch go = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(count);
        try {
            List<Future<Result>> futures = new ArrayList<>();
            for (String token : tokens.subList(0, count)) {
                futures.add(pool.submit(() -> {
                    go.await();
                    Response r = book(token, vehicleId, null);
                    return new Result(r.statusCode(), r.jsonPath().getString("rule"));
                }));
            }
            go.countDown();
            List<Result> collected = new ArrayList<>();
            for (Future<Result> f : futures) {
                collected.add(f.get(60, TimeUnit.SECONDS));
            }
            results = collected;
        } finally {
            pool.shutdownNow();
        }
    }

    @Então("a resposta tem a regra {string}")
    public void responseHasRule(String rule) {
        String actual = api.lastResponse().jsonPath().getString("rule");
        if (rule.isEmpty()) {
            assertThat(actual).isNull();
        } else {
            assertThat(actual).isEqualTo(rule);
        }
    }

    @Então("a caução de 25 € da Marta fica pré-autorizada")
    public void depositPreAuthorized() {
        long deposit = contract.current().depositCents();
        assertThat(deposit).isEqualTo(2500);
        Response created = api.lastResponse();
        assertThat(created.jsonPath().getLong("depositCents")).isEqualTo(deposit);
        Response fetched = given().accept(ContentType.JSON).header("Authorization", "Bearer " + api.guestToken())
                .get("/api/bookings/{id}", created.jsonPath().getString("id"));
        assertThat(fetched.statusCode()).as(fetched.asPrettyString()).isEqualTo(200);
        assertThat(fetched.jsonPath().getLong("depositCents")).isEqualTo(deposit);
    }

    @Então("a reserva expira 15 minutos depois do início")
    public void expiresAfterPickupWindow() {
        Response r = api.lastResponse();
        Duration window = Duration.between(Instant.parse(r.jsonPath().getString("startsAt")),
                Instant.parse(r.jsonPath().getString("expiresAt")));
        assertThat(window).isEqualTo(contract.current().pickupWindow()).isEqualTo(Duration.ofMinutes(15));
    }

    @Então("a bicicleta {string} continua {string}")
    public void bikeStays(String alias, String state) {
        bikeBecomes(alias, state);
    }

    @Então("a bicicleta {string} passa a {string}")
    public void bikeBecomes(String alias, String state) {
        VehicleView.Status expected = "Reservada".equals(state) ? VehicleView.Status.RESERVED : VehicleView.Status.AVAILABLE;
        assertThat(fleet.findById(bikes.get(alias).id())).map(VehicleView::status).hasValue(expected);
    }

    @Então("a Marta não tem nenhuma reserva registada")
    public void martaHasNoReservation() {
        String guestId = given().accept(ContentType.JSON).header("Authorization", "Bearer " + api.guestToken())
                .get("/api/auth/guest/session").jsonPath().getString("guestId");
        assertThat(reservations.findActiveForGuest(guestId)).isEmpty();
    }

    @Então("exatamente {int} pedido recebe o estado {int}")
    public void exactlyOneWithStatus(int count, int status) {
        assertThat(results.stream().filter(r -> r.status() == status)).hasSize(count);
    }

    @Então("os outros {int} pedidos recebem o estado {int} com a regra {string}")
    public void othersWithStatusAndRule(int count, int status, String rule) {
        assertThat(results.stream().filter(r -> r.status() != 201)).hasSize(count)
                .allSatisfy(r -> assertThat(r).isEqualTo(new Result(status, rule)));
    }

    private Response book(String token, UUID vehicleId, String paymentMethod) {
        Response csrf = given().get("/api/auth/csrf");
        String body = paymentMethod == null ? "{\"vehicleId\":\"%s\"}".formatted(vehicleId)
                : "{\"vehicleId\":\"%s\",\"paymentMethod\":\"%s\"}".formatted(vehicleId, paymentMethod);
        return given().cookies(csrf.getCookies()).header(csrf.jsonPath().getString("headerName"), csrf.jsonPath().getString("token"))
                .header("Authorization", "Bearer " + token).contentType(ContentType.JSON).accept(ContentType.JSON)
                .body(body).post("/api/bookings");
    }

    private String login(Guest guest) {
        // o código só existe em claro aqui: refaz-se o hash a partir de um código novo
        String code = "CODE-" + UUID.randomUUID();
        directory.save(new Guest(guest.id(), guest.stayId(), guest.ref(), guest.name(), guest.birthDate(),
                hasher.hash(code), guest.removedAt(), guest.authorization()));
        Response csrf = given().get("/api/auth/csrf");
        int n = ORIGINS.incrementAndGet();
        Response r = given().cookies(csrf.getCookies()).header(csrf.jsonPath().getString("headerName"), csrf.jsonPath().getString("token"))
                .contentType(ContentType.JSON).accept(ContentType.JSON).header("X-Forwarded-For", "10.7." + n / 250 + "." + n % 250)
                .body("{\"code\":\"" + code + "\"}").post("/api/auth/guest");
        assertThat(r.statusCode()).as(r.asPrettyString()).isEqualTo(200);
        return r.jsonPath().getString("token");
    }
}
