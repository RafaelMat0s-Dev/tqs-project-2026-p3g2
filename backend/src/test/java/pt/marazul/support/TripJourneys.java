package pt.marazul.support;

import io.restassured.http.ContentType;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import pt.marazul.booking.application.ReservationRepository;
import pt.marazul.booking.application.VehicleRepository;
import pt.marazul.fleet.api.FleetApi;
import pt.marazul.fleet.api.VehicleView;
import pt.marazul.identity.application.CodeHasher;
import pt.marazul.identity.application.GuestDirectory;
import pt.marazul.identity.domain.Guest;
import pt.marazul.identity.domain.Stay;
import pt.marazul.network.application.LocationService;
import pt.marazul.network.application.SegmentService;
import pt.marazul.network.domain.Location;
import pt.marazul.network.domain.Segment;
import pt.marazul.shared.infrastructure.ClockConfiguration;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

public final class TripJourneys {
    private static final AtomicInteger ORIGINS = new AtomicInteger();
    private static final LocalTime LATEST_TIME_OF_DAY = LocalTime.NOON;

    /**
     * Relógio real, mas recuado para o meio-dia se já passar dessa hora em Lisboa. Uma viagem ao Miradouro demora
     * 50 minutos de ida e volta e a hora-limite do contrato é às 18h00 (BR5): sem isto, os testes que usam a hora real
     * falhariam a partir das 17h11. Recuar (e nunca avançar) mantém válidos os tokens emitidos com a hora real.
     * Importar só nos testes sem relógio de teste próprio, porque é um relógio {@code @Primary}.
     */
    @TestConfiguration(proxyBeanMethods = false)
    public static class BeforeTheReturnDeadline {
        @Bean
        @Primary
        Clock beforeTheReturnDeadlineClock() {
            Clock system = Clock.system(ClockConfiguration.OPERATING_ZONE);
            ZonedDateTime now = ZonedDateTime.now(system);
            ZonedDateTime noon = now.with(LATEST_TIME_OF_DAY);
            return now.isAfter(noon) ? Clock.offset(system, Duration.between(now, noon)) : system;
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    public static class Configuration {
        @Bean
        TripJourneys tripJourneys(GuestDirectory directory, CodeHasher hasher, FleetApi fleet,
                                  ApplicationEventPublisher events, Clock clock, ReservationRepository reservations,
                                  VehicleRepository vehicles, LocationService locations, SegmentService segments) {
            return new TripJourneys(directory, hasher, fleet, events, clock, reservations, vehicles, locations, segments);
        }
    }

    public record GuestAccess(UUID guestId, String token, String code) {
        public GuestAccess(UUID guestId, String token) {
            this(guestId, token, null);
        }
    }

    public record Network(String hub, String viewpoint, String beach) { }

    private final GuestDirectory directory;
    private final CodeHasher hasher;
    private final FleetApi fleet;
    private final ApplicationEventPublisher events;
    private final Clock clock;
    private final ReservationRepository reservations;
    private final VehicleRepository vehicles;
    private final LocationService locations;
    private final SegmentService segments;

    public TripJourneys(GuestDirectory directory, CodeHasher hasher, FleetApi fleet, ApplicationEventPublisher events,
                        Clock clock, ReservationRepository reservations, VehicleRepository vehicles,
                        LocationService locations, SegmentService segments) {
        this.directory = directory;
        this.hasher = hasher;
        this.fleet = fleet;
        this.events = events;
        this.clock = clock;
        this.reservations = reservations;
        this.vehicles = vehicles;
        this.locations = locations;
        this.segments = segments;
    }

    public Network registerNetwork() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        Network network = new Network("hotel-alvina-mar-" + suffix, "miradouro-costa-norte-" + suffix,
                "praia-da-ribeira-" + suffix);
        locations.register(Location.hub(network.hub(), "Hotel Alvina Mar", 32.65, -16.91, 20));
        locations.register(Location.hub(network.beach(), "Praia da Ribeira", 32.66, -16.93, 12));
        locations.register(Location.pointOfInterest(network.viewpoint(), "Miradouro da Costa Norte", 32.85, -17.02));
        segments.register(new Segment(network.hub(), network.viewpoint(), 6200, 410, 0));
        segments.register(new Segment(network.hub(), network.beach(), 7000, 60, 10));
        return network;
    }

    public GuestAccess guest(String name) {
        Instant now = clock.instant();
        Stay stay = new Stay(UUID.randomUUID(), "ref-" + UUID.randomUUID(), now.minus(Duration.ofDays(1)),
                now.plus(Duration.ofDays(7)));
        directory.save(stay);
        String code = "CODE-" + UUID.randomUUID();
        Guest guest = new Guest(UUID.randomUUID(), stay.id(), name.toLowerCase() + "-" + UUID.randomUUID(), name,
                LocalDate.of(1990, 4, 12), hasher.hash(code), null, null);
        directory.save(guest);
        return signIn(guest.id(), code);
    }

    public GuestAccess signInAgain(GuestAccess guest) {
        return signIn(guest.guestId(), guest.code());
    }

    private GuestAccess signIn(UUID guestId, String code) {
        Response csrf = given().get("/api/auth/csrf");
        Response login = given().cookies(csrf.getCookies())
                .header(csrf.jsonPath().getString("headerName"), csrf.jsonPath().getString("token"))
                .header("X-Forwarded-For", "192.0.2." + ORIGINS.incrementAndGet())
                .contentType(ContentType.JSON).body("{\"code\":\"" + code + "\"}").post("/api/auth/guest");
        assertThat(login.statusCode()).as(login.asPrettyString()).isEqualTo(200);
        return new GuestAccess(guestId, login.jsonPath().getString("token"), code);
    }

    public VehicleView bikeAt(String hub) {
        return HubFixtures.availableBike(fleet, events, hub, "E_BIKE", 80);
    }

    public UUID reservationOf(GuestAccess guest, VehicleView bike, Duration sinceStart) {
        return ReservationFixtures.reserved(reservations, vehicles, bike.id(), guest.guestId().toString(),
                clock.instant().minus(sinceStart));
    }

    public UUID reservationOf(GuestAccess guest, VehicleView bike) {
        return reservationOf(guest, bike, Duration.ofMinutes(1));
    }

    public Response unlock(String token, UUID reservationId, String destination) {
        return unlock(token, unlockBody(reservationId, destination));
    }

    public Response unlock(String token, String body) {
        RequestSpecification request = withCsrf().body(body);
        return (token == null ? request : request.header("Authorization", "Bearer " + token)).post("/api/trips");
    }

    public Response trip(String token, Object tripId) {
        RequestSpecification request = given().accept(ContentType.JSON);
        return (token == null ? request : request.header("Authorization", "Bearer " + token)).get("/api/trips/{id}", tripId);
    }

    public static String unlockBody(UUID reservationId, String destination) {
        return destination == null ? "{\"reservationId\":\"" + reservationId + "\"}"
                : "{\"reservationId\":\"" + reservationId + "\",\"destinationCode\":\"" + destination + "\"}";
    }

    public static RequestSpecification withCsrf() {
        Response csrf = given().get("/api/auth/csrf");
        return given().cookies(csrf.getCookies())
                .header(csrf.jsonPath().getString("headerName"), csrf.jsonPath().getString("token"))
                .contentType(ContentType.JSON).accept(ContentType.JSON);
    }
}
