package pt.marazul.cucumber.steps;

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
import pt.marazul.cucumber.GuestReservations;
import pt.marazul.cucumber.MutableClock;
import pt.marazul.fleet.api.FleetApi;
import pt.marazul.fleet.api.VehicleView;
import pt.marazul.fleet.domain.VehicleStatus;
import pt.marazul.shared.infrastructure.ClockConfiguration;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

public class MaintenanceSteps {
    private static final LocalDate DAY = LocalDate.of(2026, 12, 7);

    private final Map<String, VehicleView> bikes = new HashMap<>();
    private final Map<String, UUID> ticketIds = new HashMap<>();
    private final ApiSteps api;
    private final AuthSteps auth;
    private final MutableClock clock;
    private final FleetApi fleet;
    private final ContractFacade contract;
    private final ReservationRepository reservations;
    private final GuestReservations guestReservations;
    private UUID martaReservationId;

    public MaintenanceSteps(ApiSteps api, AuthSteps auth, MutableClock clock, FleetApi fleet, ContractFacade contract,
            ReservationRepository reservations, GuestReservations guestReservations) {
        this.api = api;
        this.auth = auth;
        this.clock = clock;
        this.fleet = fleet;
        this.contract = contract;
        this.reservations = reservations;
        this.guestReservations = guestReservations;
    }

    @Dado("a bicicleta {string} disponível")
    public void availableBike(String alias) {
        fleet.activate(register(alias).id());
    }

    @Dado("a bicicleta {string} em uso")
    public void bikeInUse(String alias) {
        VehicleView bike = register(alias);
        fleet.activate(bike.id());
        fleet.markReserved(bike.id());
        fleet.startTrip(bike.id());
    }

    @Dado("a {string} com uma reserva confirmada da Marta para as {word}")
    public void reservedForMarta(String alias, String time) {
        availableBike(alias);
        ContractView terms = contract.current();
        martaReservationId = UUID.randomUUID();
        reservations.insert(Reservation.scheduled(martaReservationId, bikes.get(alias).id(), "marta-" + UUID.randomUUID(),
                at(time), terms.pickupWindow(), terms.maxDuration(), terms.depositCents(), terms.version())
                .withAuthorization("sim_bilhete_" + martaReservationId));
        guestReservations.remember("Marta", martaReservationId);
    }

    @Então("a reserva da Marta é cancelada")
    public void martaReservationCancelled() {
        Reservation reservation = reservations.findById(martaReservationId).orElseThrow();
        assertThat(reservation.status()).isEqualTo(Reservation.Status.CANCELLED);
        assertThat(reservation.cancelledAt()).isEqualTo(clock.instant());
    }

    @Quando("o Rui abre um bilhete {string} para a {string} às {string}")
    public void openTicket(String severity, String alias, String time) {
        clock.set(at(time));
        api.respondWith(post(severity, alias));
    }

    @Dado("o Rui abriu um bilhete {string} para a {string} às {string}")
    public void openedTicket(String severity, String alias, String time) {
        if (!bikes.containsKey(alias)) {
            availableBike(alias);
        }
        clock.set(at(time));
        Response response = post(severity, alias);
        assertThat(response.statusCode()).as(response.asPrettyString()).isEqualTo(201);
        ticketIds.put(alias, UUID.fromString(response.jsonPath().getString("id")));
        api.respondWith(response);
    }

    UUID ticketId(String alias) {
        return ticketIds.get(alias);
    }

    String code(String alias) {
        return bikes.get(alias).code();
    }

    @Então("o prazo do bilhete termina às {string} do mesmo dia")
    public void deadlineSameDay(String time) {
        assertDeadline(DAY, time);
    }

    @Então("o prazo do bilhete termina às {string} do dia seguinte")
    public void deadlineNextDay(String time) {
        assertDeadline(DAY.plusDays(1), time);
    }

    private void assertDeadline(LocalDate day, String time) {
        Instant deadline = Instant.parse(api.lastResponse().jsonPath().getString("deadline"));
        Instant expected = day.atTime(parse(time)).atZone(ClockConfiguration.OPERATING_ZONE).toInstant();
        assertThat(deadline).isEqualTo(expected);
    }

    @Então("o estado da bicicleta {string} é {string}")
    public void bikeStatusIs(String alias, String label) {
        VehicleView current = fleet.findById(bikes.get(alias).id()).orElseThrow();
        assertThat(VehicleStatus.valueOf(current.status().name()).label()).isEqualTo(label);
    }

    @Quando("a viagem da {string} termina")
    public void tripEnds(String alias) {
        fleet.endTrip(bikes.get(alias).id());
    }

    @Quando("o Rui consulta a lista de bilhetes às {string}")
    public void listTickets(String time) {
        clock.set(at(time));
        api.respondWith(authenticated().accept(ContentType.JSON).get("/api/tickets"));
    }

    @Então("os bilhetes aparecem pela ordem {string}")
    public void ticketsInOrder(String aliases) {
        List<String> expected = Arrays.stream(aliases.split(",")).map(String::trim).map(a -> bikes.get(a).code()).toList();
        List<String> actual = ticketCodes().stream().filter(expected::contains).toList();
        assertThat(actual).isEqualTo(expected);
    }

    @Então("só o bilhete da {string} aparece fora do prazo")
    public void onlyOverdue(String alias) {
        Response response = api.lastResponse();
        List<Map<String, Object>> tickets = response.jsonPath().getList("$");
        List<String> mine = bikes.values().stream().map(VehicleView::code).toList();
        List<String> overdue = tickets.stream()
                .filter(t -> mine.contains((String) t.get("vehicleCode")))
                .filter(t -> Boolean.TRUE.equals(t.get("overdue")))
                .map(t -> (String) t.get("vehicleCode"))
                .toList();
        assertThat(overdue).containsExactly(bikes.get(alias).code());
    }

    private List<String> ticketCodes() {
        return api.lastResponse().jsonPath().getList("vehicleCode");
    }

    private Response post(String severity, String alias) {
        String body = "{\"vehicleCode\":\"%s\",\"severity\":\"%s\",\"description\":\"Avaria reportada pelo Rui\"}"
                .formatted(bikes.get(alias).code(), severityOf(severity));
        return authenticated().header(auth.csrfHeaderName(), auth.csrfToken())
                .contentType(ContentType.JSON).accept(ContentType.JSON).body(body).post("/api/tickets");
    }

    private static String severityOf(String word) {
        return switch (word) {
            case "crítico" -> "CRITICAL";
            case "normal" -> "NORMAL";
            case "planeado" -> "PLANNED";
            default -> throw new IllegalArgumentException("Severidade não suportada: " + word);
        };
    }

    private VehicleView register(String alias) {
        for (int attempt = 0; attempt < 50; attempt++) {
            String code = "B-" + ThreadLocalRandom.current().nextInt(100, 1000);
            if (fleet.findByCode(code).isEmpty()) {
                VehicleView bike = fleet.register(code, "E_BIKE", "hotel-alvina-mar");
                bikes.put(alias, bike);
                return bike;
            }
        }
        throw new IllegalStateException("sem código B-xx livre");
    }

    private RequestSpecification authenticated() {
        RequestSpecification spec = given().cookie("XSRF-TOKEN", auth.csrfCookie());
        return auth.sessionCookie() == null ? spec : spec.cookie("marazul_session", auth.sessionCookie());
    }

    private static Instant at(String time) {
        return DAY.atTime(parse(time)).atZone(ClockConfiguration.OPERATING_ZONE).toInstant();
    }

    private static LocalTime parse(String time) {
        String[] parts = time.split("h");
        return LocalTime.of(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]));
    }
}
