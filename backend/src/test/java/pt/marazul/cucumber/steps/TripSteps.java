package pt.marazul.cucumber.steps;

import io.cucumber.java.pt.Dado;
import io.cucumber.java.pt.Então;
import io.cucumber.java.pt.Quando;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import pt.marazul.booking.api.ReservationFacade;
import pt.marazul.booking.api.ReservationView;
import pt.marazul.booking.application.ReservationRepository;
import pt.marazul.booking.application.VehicleRepository;
import pt.marazul.booking.domain.Vehicle;
import org.springframework.context.ApplicationEventPublisher;
import pt.marazul.cucumber.GuestReservations;
import pt.marazul.cucumber.MutableClock;
import pt.marazul.fleet.api.FleetApi;
import pt.marazul.identity.application.CodeHasher;
import pt.marazul.identity.application.GuestDirectory;
import pt.marazul.identity.domain.Guest;
import pt.marazul.identity.domain.Stay;
import pt.marazul.support.FleetFixtures;
import pt.marazul.shared.infrastructure.ClockConfiguration;
import pt.marazul.trip.application.ReservationExpiryService;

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

public class TripSteps {
    private static final LocalDate DAY = LocalDate.of(2026, 12, 1);
    private static final AtomicInteger ORIGINS = new AtomicInteger();
    private static final Map<String, Vehicle.Status> VEHICLE_STATES =
            Map.of("Disponível", Vehicle.Status.AVAILABLE, "Reservada", Vehicle.Status.RESERVED, "Em uso", Vehicle.Status.IN_USE);
    private static final Map<String, ReservationView.State> RESERVATION_STATES =
            Map.of("Reservada", ReservationView.State.RESERVED, "Expirada", ReservationView.State.EXPIRED);

    private final ApiSteps api;
    private final MutableClock clock;
    private final ReservationRepository reservationRepository;
    private final ReservationFacade facade;
    private final VehicleRepository vehicles;
    private final ReservationExpiryService expiry;
    private final FleetApi fleet;
    private final ApplicationEventPublisher events;
    private final GuestDirectory directory;
    private final CodeHasher hasher;
    private final GuestReservations guestReservations;
    private final Map<String, GuestAccess> guests = new HashMap<>();
    private UUID vehicleId;
    private UUID reservationId;
    private Instant start;

    private record GuestAccess(String guestId, String token) { }

    public TripSteps(ApiSteps api, MutableClock clock, ReservationRepository reservationRepository, ReservationFacade facade,
                     VehicleRepository vehicles, ReservationExpiryService expiry,
                     FleetApi fleet, ApplicationEventPublisher events,
                     GuestDirectory directory, CodeHasher hasher, GuestReservations guestReservations) {
        this.guestReservations = guestReservations;
        this.directory = directory;
        this.hasher = hasher;
        this.fleet = fleet;
        this.events = events;
        this.api = api;
        this.clock = clock;
        this.reservationRepository = reservationRepository;
        this.facade = facade;
        this.vehicles = vehicles;
        this.expiry = expiry;
    }

    @Dado("uma reserva da/do {word} que começou/começa às {int}h{int}")
    public void umaReservaQueComecouAs(String guest, int hour, int minute) {
        vehicleId = FleetFixtures.availableVehicle(fleet, events, 80);
        start = at(hour, minute, 0);
        clock.set(start);
        reservationId = pt.marazul.support.ReservationFixtures.reserved(reservationRepository, vehicles, vehicleId, guest(guest).guestId(), start);
        guestReservations.remember(guest, reservationId);
    }

    @Quando("a/o {word} desbloqueia às {int}h{int} e {int} s")
    public void desbloqueiaAs(String guest, int hour, int minute, int second) {
        clock.set(at(hour, minute, second));
        api.autenticarComoHospede(guest(guest).token());
        api.envioOPedido("/api/trips", "{\"reservationId\":\"" + reservationId + "\"}");
    }

    @Quando("a/o {word} desbloqueia às {int}h{int} e {int} s enviando o identificador da/do {word}")
    public void desbloqueiaComOIdentificadorDeOutro(String guest, int hour, int minute, int second, String other) {
        clock.set(at(hour, minute, second));
        api.autenticarComoHospede(guest(guest).token());
        api.envioOPedido("/api/trips",
                "{\"reservationId\":\"" + reservationId + "\",\"guestId\":\"" + guest(other).guestId() + "\"}");
    }

    @Quando("alguém desbloqueia sem sessão às {int}h{int} e {int} s")
    public void desbloqueiaSemSessao(int hour, int minute, int second) {
        clock.set(at(hour, minute, second));
        api.envioOPedido("/api/trips", "{\"reservationId\":\"" + reservationId + "\"}");
    }

    @Quando("passam {int} minutos e {int} s sobre o início")
    public void passamMinutosSobreOInicio(int minutes, int seconds) {
        clock.set(start.plusSeconds(minutes * 60L + seconds));
        expiry.expireOverdue();
    }

    @Então("a viagem começa")
    public void aViagemComeca() {
        api.aRespostaTemOEstado(201);
        assertThat(api.lastResponse().jsonPath().getString("reservationId")).isEqualTo(reservationId.toString());
    }

    @Então("a bicicleta passa a {string}")
    public void aBicicletaPassaA(String state) {
        assertThat(vehicles.findById(vehicleId)).map(Vehicle::status).hasValue(VEHICLE_STATES.get(state));
    }

    @Então("a reserva passa a {string}")
    public void aReservaPassaA(String state) {
        assertThat(facade.find(reservationId)).map(ReservationView::state).hasValue(RESERVATION_STATES.get(state));
    }

    @Então("a reserva continua {string}")
    public void aReservaContinuaA(String state) {
        aReservaPassaA(state);
    }

    private GuestAccess guest(String name) {
        return guests.computeIfAbsent(name, this::newGuest);
    }

    private static String origin() {
        int n = ORIGINS.incrementAndGet();
        return "198.18." + n / 250 + "." + n % 250;
    }

    private GuestAccess newGuest(String name) {
        Instant now = clock.instant();
        Stay stay = new Stay(UUID.randomUUID(), "ref-" + UUID.randomUUID(), now.minus(Duration.ofDays(1)), now.plus(Duration.ofDays(7)));
        directory.save(stay);
        String code = "CODE-" + UUID.randomUUID();
        Guest guest = new Guest(UUID.randomUUID(), stay.id(), name.toLowerCase() + "-" + UUID.randomUUID(), name,
                LocalDate.of(1990, 4, 12), hasher.hash(code), null, null);
        directory.save(guest);
        Response csrf = given().get("/api/auth/csrf");
        Response login = given().cookies(csrf.getCookies())
                .header(csrf.jsonPath().getString("headerName"), csrf.jsonPath().getString("token"))
                .header("X-Forwarded-For", origin())
                .contentType(ContentType.JSON).accept(ContentType.JSON)
                .body("{\"code\":\"" + code + "\"}").post("/api/auth/guest");
        assertThat(login.statusCode()).as(login.asPrettyString()).isEqualTo(200);
        return new GuestAccess(guest.id().toString(), login.jsonPath().getString("token"));
    }

    private static Instant at(int hour, int minute, int second) {
        return DAY.atTime(LocalTime.of(hour, minute, second)).atZone(ClockConfiguration.OPERATING_ZONE).toInstant();
    }
}
