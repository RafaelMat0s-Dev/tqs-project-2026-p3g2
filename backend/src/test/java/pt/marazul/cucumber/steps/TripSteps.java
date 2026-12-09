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
import pt.marazul.booking.domain.Reservation;
import pt.marazul.booking.domain.Vehicle;
import org.springframework.context.ApplicationEventPublisher;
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

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

public class TripSteps {
    private static final LocalDate DAY = LocalDate.of(2026, 12, 1);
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
    private final Map<String, Account> guests = new HashMap<>();
    private UUID vehicleId;
    private UUID reservationId;
    private Instant start;

    public TripSteps(ApiSteps api, MutableClock clock, ReservationRepository reservationRepository, ReservationFacade facade,
                     VehicleRepository vehicles, ReservationExpiryService expiry,
                     FleetApi fleet, ApplicationEventPublisher events,
                     GuestDirectory directory, CodeHasher hasher) {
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
        reservationId = pt.marazul.support.ReservationFixtures.reserved(reservationRepository, vehicles, vehicleId, guest(guest).id(), start);
    }

    @Quando("a/o {word} desbloqueia às {int}h{int} e {int} s")
    public void desbloqueiaAs(String guest, int hour, int minute, int second) {
        clock.set(at(hour, minute, second));
        signIn(guest);
        api.envioOPedido("/api/trips", "{\"reservationId\":\"" + reservationId + "\"}");
    }

    @Quando("a/o {word} desbloqueia às {int}h{int} e {int} s enviando o identificador da/do {word}")
    public void desbloqueiaComOIdentificadorDeOutro(String guest, int hour, int minute, int second, String other) {
        clock.set(at(hour, minute, second));
        signIn(guest);
        api.envioOPedido("/api/trips",
                "{\"reservationId\":\"" + reservationId + "\",\"guestId\":\"" + guest(other).id() + "\"}");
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

    private Account guest(String name) {
        return guests.computeIfAbsent(name, this::register);
    }

    private Account register(String name) {
        Stay stay = new Stay(UUID.randomUUID(), "ref-" + UUID.randomUUID(),
                at(0, 0, 0).minus(Duration.ofDays(1)), at(0, 0, 0).plus(Duration.ofDays(7)));
        directory.save(stay);
        UUID id = UUID.randomUUID();
        String code = "TRIP-" + UUID.randomUUID();
        directory.save(new Guest(id, stay.id(), name.toLowerCase(), name, LocalDate.of(1990, 4, 12), hasher.hash(code),
                null, null));
        return new Account(id.toString(), code);
    }

    private void signIn(String name) {
        Response csrf = given().get("/api/auth/csrf");
        Response login = given().cookies(csrf.getCookies())
                .header(csrf.jsonPath().getString("headerName"), csrf.jsonPath().getString("token"))
                .contentType(ContentType.JSON).accept(ContentType.JSON)
                .body("{\"code\":\"" + guest(name).code() + "\"}").post("/api/auth/guest");
        assertThat(login.statusCode()).as(login.asPrettyString()).isEqualTo(200);
        api.autenticarComoHospede(login.jsonPath().getString("token"));
    }

    private record Account(String id, String code) {
    }

    private static Instant at(int hour, int minute, int second) {
        return DAY.atTime(LocalTime.of(hour, minute, second)).atZone(ClockConfiguration.OPERATING_ZONE).toInstant();
    }

    /** A reserva do cenário, depois de confirmar que pertence a este hóspede. */
    Reservation reservationOf(String guest) {
        Reservation reservation = reservationRepository.findById(reservationId).orElseThrow();
        assertThat(reservation.guestId()).as("dona da reserva").isEqualTo(guest(guest).id());
        return reservation;
    }
}
