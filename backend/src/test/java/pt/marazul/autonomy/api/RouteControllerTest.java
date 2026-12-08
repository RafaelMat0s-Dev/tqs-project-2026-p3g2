package pt.marazul.autonomy.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import pt.marazul.autonomy.application.Route;
import pt.marazul.identity.application.GuestLoginService;
import pt.marazul.identity.application.GuestSession;
import pt.marazul.identity.application.JwtService;
import pt.marazul.identity.application.StaffAccountService;
import pt.marazul.identity.infrastructure.SecurityConfiguration;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.hamcrest.Matchers.nullValue;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(RouteController.class)
@Import(SecurityConfiguration.class)
class RouteControllerTest {
    private static final String HOTEL = "hotel-alvina-mar";
    private static final String PRAIA = "praia-da-ribeira";
    private static final String MARTA = "Bearer sessao-da-marta";

    @Autowired
    MockMvc mvc;

    @MockitoBean
    AutonomyApi autonomy;

    @MockitoBean
    JwtService jwt;

    @MockitoBean
    GuestLoginService guestLogin;

    @MockitoBean
    StaffAccountService staffAccounts;

    @Test
    @WithMockUser(roles = "COORDINATOR")
    void aKnownRouteReturnsConsumptionWithOneDecimalAndTheRequiredBattery() throws Exception {
        when(autonomy.route(HOTEL, PRAIA)).thenReturn(Optional.of(new Route(141, 30)));

        mvc.perform(get("/api/hubs/{hub}/percurso", HOTEL).param("destino", PRAIA))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.origin").value(HOTEL))
                .andExpect(jsonPath("$.destination").value(PRAIA))
                .andExpect(jsonPath("$.known").value(true))
                .andExpect(jsonPath("$.consumptionPp").value(14.1))
                .andExpect(jsonPath("$.requiredBatteryPercentage").value(30));
    }

    @Test
    @WithMockUser(roles = "COORDINATOR")
    void aWholeNumberOfPercentagePointsKeepsOneDecimal() throws Exception {
        when(autonomy.route(HOTEL, PRAIA)).thenReturn(Optional.of(new Route(140, 29)));

        mvc.perform(get("/api/hubs/{hub}/percurso", HOTEL).param("destino", PRAIA))
                .andExpect(jsonPath("$.consumptionPp").value(14.0));
    }

    @Test
    @WithMockUser(roles = "COORDINATOR")
    void withoutARouteTheAnswerIs200WithKnownFalseAndNullFigures() throws Exception {
        when(autonomy.route(HOTEL, "sao-bras")).thenReturn(Optional.empty());

        mvc.perform(get("/api/hubs/{hub}/percurso", HOTEL).param("destino", "sao-bras"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.known").value(false))
                .andExpect(jsonPath("$.consumptionPp").value(nullValue()))
                .andExpect(jsonPath("$.requiredBatteryPercentage").value(nullValue()));
    }

    @Test
    @WithMockUser(roles = "COORDINATOR")
    void aMissingDestinationIs200WithKnownFalse() throws Exception {
        mvc.perform(get("/api/hubs/{hub}/percurso", HOTEL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.known").value(false))
                .andExpect(jsonPath("$.consumptionPp").value(nullValue()));
    }

    @Test
    @WithMockUser(roles = "COORDINATOR")
    void anEmptyDestinationIs200WithKnownFalse() throws Exception {
        mvc.perform(get("/api/hubs/{hub}/percurso", HOTEL).param("destino", ""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.known").value(false));
    }

    @Test
    void withoutASessionTheRouteIsRefused() throws Exception {
        mvc.perform(get("/api/hubs/{hub}/percurso", HOTEL).param("destino", PRAIA))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void aGuestSessionCanAskForTheRoute() throws Exception {
        when(guestLogin.session("sessao-da-marta")).thenReturn(
                Optional.of(new GuestSession(UUID.randomUUID(), "Marta", Instant.parse("2999-01-01T00:00:00Z"))));
        when(autonomy.route(HOTEL, PRAIA)).thenReturn(Optional.of(new Route(141, 30)));

        mvc.perform(get("/api/hubs/{hub}/percurso", HOTEL).param("destino", PRAIA).header(AUTHORIZATION, MARTA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.known").value(true));
    }
}
