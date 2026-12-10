package pt.marazul.trip.api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import pt.marazul.booking.api.BookingReservationFacade;
import pt.marazul.booking.application.ReservationActivationService;
import pt.marazul.booking.application.ReservationRepository;
import pt.marazul.booking.application.ReservationService;
import pt.marazul.booking.application.VehicleRepository;
import pt.marazul.booking.domain.Vehicle;
import pt.marazul.booking.infrastructure.ContractMinimumBatteryAdapter;
import pt.marazul.booking.infrastructure.InMemoryReservationRepository;
import pt.marazul.booking.infrastructure.InMemoryVehicleRepository;
import pt.marazul.identity.application.GuestLoginService;
import pt.marazul.identity.application.GuestSession;
import pt.marazul.identity.application.JwtService;
import pt.marazul.identity.application.StaffAccountService;
import pt.marazul.identity.infrastructure.SecurityConfiguration;
import pt.marazul.support.FixedContractFacade;
import pt.marazul.trip.application.AutonomyPort;
import pt.marazul.trip.application.DestinationPort;
import pt.marazul.trip.application.FakeAutonomyPort;
import pt.marazul.trip.application.FleetVehiclePort;
import pt.marazul.trip.application.TripService;
import pt.marazul.trip.application.UnlockService;
import pt.marazul.trip.domain.ReturnWarning;
import pt.marazul.trip.domain.Trip;
import pt.marazul.trip.domain.TripFixtures;
import pt.marazul.trip.infrastructure.BookingReservationAdapter;
import pt.marazul.trip.infrastructure.ContractPickupWindowAdapter;
import pt.marazul.trip.infrastructure.ContractReturnDeadlineAdapter;
import pt.marazul.trip.infrastructure.InMemoryTripRepository;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.mockito.Mockito.when;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TripController.class)
@Import({SecurityConfiguration.class, UnlockService.class, TripService.class, BookingReservationAdapter.class,
        ContractPickupWindowAdapter.class, ContractReturnDeadlineAdapter.class, InMemoryTripRepository.class,
        BookingReservationFacade.class, ReservationService.class, ReservationActivationService.class,
        InMemoryVehicleRepository.class,
        InMemoryReservationRepository.class, FixedContractFacade.class, ContractMinimumBatteryAdapter.class,
        TripControllerTest.FixedTime.class, pt.marazul.support.BookingPortsTestConfig.class})
class TripControllerTest {
    static final Instant NOW = Instant.parse("2026-12-01T15:17:00Z");
    private static final String MARTA_TOKEN = "Bearer sessao-da-marta";
    private static final String PEDRO_TOKEN = "Bearer sessao-do-pedro";
    private static final String VIEWPOINT = "miradouro-costa-norte";
    private static final String BEACH = "praia-da-ribeira";

    @TestConfiguration(proxyBeanMethods = false)
    static class FixedTime {
        @Bean
        Clock clock() {
            return Clock.fixed(NOW, ZoneOffset.UTC);
        }

        @Bean
        FleetVehiclePort fleetVehiclePort() {
            return vehicleId -> Optional.of(new FleetVehiclePort.TripVehicle("B-17", TripFixtures.HUB));
        }

        @Bean
        DestinationPort destinationPort() {
            return Set.of(VIEWPOINT, BEACH)::contains;
        }

        @Bean
        AutonomyPort autonomyPort() {
            return new FakeAutonomyPort(new BigDecimal("24.3"));
        }
    }

    @Autowired
    MockMvc mvc;

    @Autowired
    VehicleRepository vehicles;

    @Autowired
    ReservationRepository reservationRepository;

    @Autowired
    InMemoryTripRepository trips;

    @MockitoBean
    JwtService jwt;

    @MockitoBean
    GuestLoginService guestLogin;

    @MockitoBean
    StaffAccountService staffAccounts;

    private final UUID marta = UUID.randomUUID();
    private final UUID pedro = UUID.randomUUID();

    @BeforeEach
    void guestsAreLoggedIn() {
        when(guestLogin.session("sessao-da-marta")).thenReturn(Optional.of(session(marta, "Marta")));
        when(guestLogin.session("sessao-do-pedro")).thenReturn(Optional.of(session(pedro, "Pedro")));
    }

    private static GuestSession session(UUID guestId, String name) {
        return new GuestSession(guestId, name, Instant.parse("2999-01-01T00:00:00Z"));
    }

    private UUID reservationFor(UUID guestId, String startsAt) {
        UUID vehicleId = UUID.randomUUID();
        vehicles.save(new Vehicle(vehicleId, "B-17", "hotel-alvina-mar", "E_BIKE", 80, Vehicle.Status.AVAILABLE));
        return pt.marazul.support.ReservationFixtures.reserved(reservationRepository, vehicles, vehicleId,
                guestId.toString(), Instant.parse(startsAt));
    }

    private ResultActions unlock(String token, String body) throws Exception {
        var request = post("/api/trips").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body);
        return mvc.perform(token == null ? request : request.header(AUTHORIZATION, token));
    }

    private static String body(Object reservationId, String destination) {
        return destination == null ? "{\"reservationId\":\"" + reservationId + "\"}"
                : "{\"reservationId\":\"" + reservationId + "\",\"destinationCode\":\"" + destination + "\"}";
    }

    @Test
    void unlockingInsideTheWindowStartsATripWithoutADestination() throws Exception {
        UUID id = reservationFor(marta, "2026-12-01T15:02:00Z");

        unlock(MARTA_TOKEN, body(id, null)).andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.reservationId").value(id.toString()))
                .andExpect(jsonPath("$.vehicleId").isNotEmpty())
                .andExpect(jsonPath("$.vehicleCode").value("B-17"))
                .andExpect(jsonPath("$.startedAt").value("2026-12-01T15:17:00Z"))
                .andExpect(jsonPath("$.originHubCode").value("hotel-alvina-mar"))
                .andExpect(jsonPath("$.destinationCode").doesNotExist())
                .andExpect(jsonPath("$.returnRequiredPercentage").doesNotExist())
                .andExpect(jsonPath("$.returnWarning").doesNotExist());
    }

    @Test
    void aDestinationIsEchoedWithTheReturnRequirement() throws Exception {
        UUID id = reservationFor(marta, "2026-12-01T15:02:00Z");

        unlock(MARTA_TOKEN, body(id, VIEWPOINT)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.destinationCode").value(VIEWPOINT))
                .andExpect(jsonPath("$.returnRequiredPercentage").value(24.3));
    }

    @Test
    void aGuestIdInTheBodyIsIgnoredAndTheTokenGuestIsUsed() throws Exception {
        UUID id = reservationFor(marta, "2026-12-01T15:02:00Z");

        unlock(PEDRO_TOKEN, "{\"reservationId\":\"" + id + "\",\"guestId\":\"" + marta + "\"}")
                .andExpect(status().isForbidden());
        unlock(MARTA_TOKEN, "{\"reservationId\":\"" + id + "\",\"guestId\":\"" + pedro + "\"}")
                .andExpect(status().isCreated());
    }

    @Test
    void anUnknownDestinationIs400WithTheInvalidRequestType() throws Exception {
        UUID id = reservationFor(marta, "2026-12-01T15:02:00Z");

        unlock(MARTA_TOKEN, body(id, "sitio-desconhecido")).andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("urn:marazul:erro:pedido-invalido"))
                .andExpect(jsonPath("$.detail").value("Destino desconhecido."));
    }

    @Test
    void aDestinationLongerThan64CharactersIs400() throws Exception {
        UUID id = reservationFor(marta, "2026-12-01T15:02:00Z");

        unlock(MARTA_TOKEN, body(id, "a".repeat(65))).andExpect(status().isBadRequest());
    }

    @Test
    void unlockingAfterTheWindowIsA422WithBr6() throws Exception {
        UUID id = reservationFor(marta, "2026-12-01T15:01:59Z");

        unlock(MARTA_TOKEN, body(id, null)).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.rule").value("BR6"));
    }

    @Test
    void anotherGuestsReservationIsForbidden() throws Exception {
        UUID id = reservationFor(pedro, "2026-12-01T15:02:00Z");

        unlock(MARTA_TOKEN, body(id, null)).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.title").value("Sem permissão"));
    }

    @Test
    void anUnknownReservationIsNotFound() throws Exception {
        unlock(MARTA_TOKEN, body(UUID.randomUUID(), null)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.type").value("urn:marazul:erro:nao-encontrado"));
    }

    @Test
    void aMalformedRequestIsA400() throws Exception {
        unlock(MARTA_TOKEN, body("not-a-uuid", null)).andExpect(status().isBadRequest());
    }

    @Test
    void withoutATokenUnlockingIs401() throws Exception {
        unlock(null, body(UUID.randomUUID(), null)).andExpect(status().isUnauthorized());
    }

    @Test
    void staffCannotUnlock() throws Exception {
        mvc.perform(post("/api/trips").with(csrf()).with(user("rui.sampaio").roles("COORDINATOR"))
                .contentType(MediaType.APPLICATION_JSON).content(body(UUID.randomUUID(), null)))
                .andExpect(status().isForbidden());
    }

    @Test
    void theGuestReadsHerOwnTripWithItsReturnWarning() throws Exception {
        Trip trip = trips.save(TripFixtures.toViewpoint("B-17", marta.toString())
                .withReturnWarning(new ReturnWarning(Instant.parse("2026-12-01T15:20:03Z"), 24)));

        mvc.perform(get("/api/trips/{id}", trip.id()).header(AUTHORIZATION, MARTA_TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(trip.id().toString()))
                .andExpect(jsonPath("$.returnRequiredPercentage").value(24.3))
                .andExpect(jsonPath("$.returnWarning.issuedAt").value("2026-12-01T15:20:03Z"))
                .andExpect(jsonPath("$.returnWarning.batteryPercentage").value(24));
    }

    @Test
    void anotherGuestsTripIsNotFound() throws Exception {
        Trip trip = trips.save(TripFixtures.toViewpoint("B-17", marta.toString()));

        mvc.perform(get("/api/trips/{id}", trip.id()).header(AUTHORIZATION, PEDRO_TOKEN))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.type").value("urn:marazul:erro:nao-encontrado"));
    }

    @Test
    void anUnknownTripIsNotFound() throws Exception {
        mvc.perform(get("/api/trips/{id}", UUID.randomUUID()).header(AUTHORIZATION, MARTA_TOKEN))
                .andExpect(status().isNotFound());
    }

    @Test
    void withoutATokenReadingATripIs401() throws Exception {
        mvc.perform(get("/api/trips/{id}", UUID.randomUUID())).andExpect(status().isUnauthorized());
    }

    @Test
    void staffCannotReadATrip() throws Exception {
        mvc.perform(get("/api/trips/{id}", UUID.randomUUID()).with(user("rui.sampaio").roles("COORDINATOR")))
                .andExpect(status().isForbidden());
    }
}
