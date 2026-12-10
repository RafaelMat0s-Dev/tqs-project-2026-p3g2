package pt.marazul.booking.api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import pt.marazul.booking.application.DestinationEligibilityPort;
import pt.marazul.booking.application.HubVehicleCatalog;
import pt.marazul.booking.application.MinimumBatteryPort;
import pt.marazul.booking.application.VehicleSearchService;
import pt.marazul.booking.domain.HubVehicle;
import pt.marazul.booking.domain.Vehicle;
import pt.marazul.identity.application.GuestLoginService;
import pt.marazul.identity.application.GuestSession;
import pt.marazul.identity.application.JwtService;
import pt.marazul.identity.application.StaffAccountService;
import pt.marazul.identity.infrastructure.SecurityConfiguration;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(VehicleSearchController.class)
@Import({SecurityConfiguration.class, VehicleSearchService.class, pt.marazul.support.BookingPortsTestConfig.class,
        VehicleSearchControllerTest.FixedClock.class})
class VehicleSearchControllerTest {
    private static final String HUB = "hotel-alvina-mar";
    private static final String MARTA = "Bearer sessao-da-marta";
    private static final UUID B17 = UUID.fromString("00000000-0000-0000-0000-000000000017");

    @org.springframework.boot.test.context.TestConfiguration(proxyBeanMethods = false)
    static class FixedClock {
        @org.springframework.context.annotation.Bean
        java.time.Clock clock() {
            return java.time.Clock.fixed(Instant.parse("2026-12-10T10:00:00Z"), java.time.ZoneOffset.UTC);
        }
    }

    @Autowired
    MockMvc mvc;

    @MockitoBean
    pt.marazul.booking.application.ReservationRepository reservations;

    @MockitoBean
    HubVehicleCatalog catalog;

    @MockitoBean
    MinimumBatteryPort minimumBattery;

    @MockitoBean
    DestinationEligibilityPort destinations;

    @MockitoBean
    JwtService jwt;

    @MockitoBean
    GuestLoginService guestLogin;

    @MockitoBean
    StaffAccountService staffAccounts;

    @BeforeEach
    void contractAndFleet() {
        when(guestLogin.session("sessao-da-marta")).thenReturn(
                Optional.of(new GuestSession(UUID.randomUUID(), "Marta", Instant.parse("2999-01-01T00:00:00Z"))));
        when(minimumBattery.minimumBatteryPercentage()).thenReturn(25);
        when(catalog.availableAt(HUB)).thenReturn(List.of(
                new HubVehicle(UUID.randomUUID(), "B-16", HUB, "E_BIKE", 24, Vehicle.Status.AVAILABLE),
                new HubVehicle(B17, "B-17", HUB, "E_BIKE", 25, Vehicle.Status.AVAILABLE),
                new HubVehicle(UUID.randomUUID(), "B-30", HUB, "CARGO", 90, Vehicle.Status.AVAILABLE)));
    }

    @Test
    void theGuestSeesOnlyReservableBikesWithTheFullestFirst() throws Exception {
        mvc.perform(get("/api/hubs/{hub}/vehicles", HUB).header(AUTHORIZATION, MARTA))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].code").value("B-30"))
                .andExpect(jsonPath("$[1].id").value(B17.toString()))
                .andExpect(jsonPath("$[1].code").value("B-17"))
                .andExpect(jsonPath("$[1].type").value("E_BIKE"))
                .andExpect(jsonPath("$[1].batteryPercentage").value(25));
    }

    @Test
    void theTypeFilterIsPassedAsAQueryParameter() throws Exception {
        mvc.perform(get("/api/hubs/{hub}/vehicles", HUB).header(AUTHORIZATION, MARTA).param("type", "CARGO"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].code").value("B-30"));
    }

    @Test
    void theDestinationIsPassedAsAQueryParameterAndFiltersByTheRouteMinimum() throws Exception {
        when(destinations.requiredBatteryPercentage(HUB, "praia-da-ribeira")).thenReturn(Optional.of(30));

        mvc.perform(get("/api/hubs/{hub}/vehicles", HUB).header(AUTHORIZATION, MARTA).param("destino", "praia-da-ribeira"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].code").value("B-30"));
        verify(destinations).requiredBatteryPercentage(HUB, "praia-da-ribeira");
    }

    @ParameterizedTest(name = "destino \"{0}\" conta como sem destino")
    @ValueSource(strings = {"", " ", "   "})
    void anEmptyOrBlankDestinationIsTreatedAsNoDestination(String raw) throws Exception {
        mvc.perform(get("/api/hubs/{hub}/vehicles", HUB).header(AUTHORIZATION, MARTA).param("destino", raw))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
        verify(destinations, never()).requiredBatteryPercentage(any(), any());
    }

    @Test
    void withoutADestinationThePortIsNotAsked() throws Exception {
        mvc.perform(get("/api/hubs/{hub}/vehicles", HUB).header(AUTHORIZATION, MARTA)).andExpect(status().isOk());
        verifyNoInteractions(destinations);
    }

    @Test
    void aHubWithNoBikesAnswersAnEmptyList() throws Exception {
        mvc.perform(get("/api/hubs/{hub}/vehicles", "praia-da-ribeira").header(AUTHORIZATION, MARTA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    @WithMockUser(roles = "COORDINATOR")
    void staffCanAlsoSearch() throws Exception {
        mvc.perform(get("/api/hubs/{hub}/vehicles", HUB)).andExpect(status().isOk());
    }

    @Test
    void withoutASessionTheSearchIsRefused() throws Exception {
        mvc.perform(get("/api/hubs/{hub}/vehicles", HUB))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("urn:marazul:erro:nao-autenticado"));
    }

    @Test
    void anUnknownOrExpiredSessionTokenIsRefused() throws Exception {
        when(guestLogin.session("expirada")).thenReturn(Optional.empty());

        mvc.perform(get("/api/hubs/{hub}/vehicles", HUB).header(AUTHORIZATION, "Bearer expirada"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void aHeaderThatIsNotABearerTokenIsRefused() throws Exception {
        mvc.perform(get("/api/hubs/{hub}/vehicles", HUB).header(AUTHORIZATION, "Basic sessao-da-marta"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void theGuestSessionOnlyOpensTheSearchAndNothingElse() throws Exception {
        mvc.perform(get("/api/contract").header(AUTHORIZATION, MARTA))
                .andExpect(status().isUnauthorized());
    }
}
