package pt.marazul.network.api;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import pt.marazul.identity.api.IdentityController;
import pt.marazul.identity.application.GuestLoginService;
import pt.marazul.identity.application.JwtService;
import pt.marazul.identity.application.StaffAccountService;
import pt.marazul.identity.domain.StaffAccount;
import pt.marazul.identity.domain.StaffRole;
import pt.marazul.identity.infrastructure.SecurityConfiguration;
import pt.marazul.network.application.InMemoryLocations;
import pt.marazul.network.application.LocationRepository;
import pt.marazul.network.application.LocationService;
import pt.marazul.network.application.ParkedVehiclesPort;
import pt.marazul.shared.api.ApiExceptionHandler;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static org.hamcrest.Matchers.hasItem;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(LocationController.class)
@Import({SecurityConfiguration.class, JwtService.class, ApiExceptionHandler.class, LocationService.class,
        LocationControllerTest.Fixtures.class})
@WithMockUser(roles = "COORDINATOR")
class LocationControllerTest {
    static final Map<String, Integer> PARKED = new ConcurrentHashMap<>();

    @TestConfiguration(proxyBeanMethods = false)
    static class Fixtures {
        @Bean
        LocationRepository locationRepository() {
            return new InMemoryLocations();
        }

        @Bean
        ParkedVehiclesPort parkedVehicles() {
            return () -> Map.copyOf(PARKED);
        }
    }

    @Autowired
    MockMvc mvc;

    @Autowired
    JwtService jwt;

    @MockitoBean
    StaffAccountService staffAccounts;

    @MockitoBean
    GuestLoginService guestLogin;

    private final String suffix = UUID.randomUUID().toString().substring(0, 8);
    private final String hotel = "hotel-alvina-mar-" + suffix;
    private final String viewpoint = "miradouro-da-costa-norte-" + suffix;

    private String hubBody(int docks) {
        return "{\"code\":\"" + hotel + "\",\"name\":\"Hotel Alvina Mar\",\"latitude\":32.65,"
                + "\"longitude\":-16.91,\"docks\":" + docks + "}";
    }

    private String pointOfInterestBody() {
        return "{\"code\":\"" + viewpoint + "\",\"name\":\"Miradouro da Costa Norte\",\"latitude\":32.85,"
                + "\"longitude\":-17.02}";
    }

    private ResultActions postJson(String path, String json) throws Exception {
        return mvc.perform(post(path).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private String inList(String code) {
        return "$[?(@.code == '" + code + "')]";
    }

    @Test
    void theOperatorCreatesAHub() throws Exception {
        postJson("/api/hubs", hubBody(12))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value(hotel))
                .andExpect(jsonPath("$.name").value("Hotel Alvina Mar"))
                .andExpect(jsonPath("$.kind").value("HUB"))
                .andExpect(jsonPath("$.latitude").value(32.65))
                .andExpect(jsonPath("$.longitude").value(-16.91))
                .andExpect(jsonPath("$.docks").value(12))
                .andExpect(jsonPath("$.acceptsReturns").value(true));
    }

    @ParameterizedTest(name = "um hub com {0} docas é criado")
    @ValueSource(ints = {4, 40})
    void hubsOnTheLimitsAreCreated(int docks) throws Exception {
        postJson("/api/hubs", hubBody(docks)).andExpect(status().isCreated());
    }

    @ParameterizedTest(name = "um hub com {0} docas dá 422 com a BR12")
    @ValueSource(ints = {3, 41})
    void hubsOutsideTheLimitsAre422WithBr12(int docks) throws Exception {
        postJson("/api/hubs", hubBody(docks))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.rule").value("BR12"));
    }

    @Test
    void anInvalidCodeIs422() throws Exception {
        postJson("/api/hubs", hubBody(12).replace(hotel, "Hotel Alvina Mar"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.rule").value("LOCATION"));
    }

    @Test
    void aHubWithoutDocksIs400() throws Exception {
        postJson("/api/hubs", hubBody(12).replace(",\"docks\":12", "")).andExpect(status().isBadRequest());
    }

    @Test
    void theSameCodeTwiceIs409() throws Exception {
        postJson("/api/hubs", hubBody(12)).andExpect(status().isCreated());

        postJson("/api/hubs", hubBody(12))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.rule").value(LocationService.LOCATION_EXISTS));
    }

    @Test
    void theOperatorCreatesAPointOfInterest() throws Exception {
        postJson("/api/points-of-interest", pointOfInterestBody())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value(viewpoint))
                .andExpect(jsonPath("$.kind").value("POINT_OF_INTEREST"))
                .andExpect(jsonPath("$.docks").doesNotExist())
                .andExpect(jsonPath("$.acceptsReturns").value(false));
    }

    @Test
    void aPointOfInterestWithoutCoordinatesIs400() throws Exception {
        postJson("/api/points-of-interest", pointOfInterestBody().replace(",\"latitude\":32.85", ""))
                .andExpect(status().isBadRequest());
    }

    @Test
    void theNetworkShowsTheFreeDocksOfAHub() throws Exception {
        postJson("/api/hubs", hubBody(12)).andExpect(status().isCreated());
        PARKED.put(hotel, 5);

        mvc.perform(get("/api/locations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath(inList(hotel) + ".freeDocks").value(7))
                .andExpect(jsonPath(inList(hotel) + ".docks").value(12))
                .andExpect(jsonPath(inList(hotel) + ".acceptsReturns").value(true));
    }

    @Test
    void theNetworkShowsAPointOfInterestAsADestinationWithoutReturns() throws Exception {
        postJson("/api/points-of-interest", pointOfInterestBody()).andExpect(status().isCreated());

        mvc.perform(get("/api/locations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].code", hasItem(viewpoint)))
                .andExpect(jsonPath(inList(viewpoint) + ".acceptsReturns").value(false))
                .andExpect(jsonPath(inList(viewpoint) + ".freeDocks").isEmpty())
                .andExpect(jsonPath(inList(viewpoint) + ".docks").isEmpty());
    }

    @ParameterizedTest(name = "{0} cria hubs")
    @ValueSource(strings = {"COORDINATOR", "TECHNICIAN"})
    void operatorsAndTechniciansCreateHubs(String role) throws Exception {
        mvc.perform(post("/api/hubs").with(csrf()).with(user("staff").roles(role))
                        .contentType(MediaType.APPLICATION_JSON).content(hubBody(12)))
                .andExpect(status().isCreated());
    }

    @ParameterizedTest(name = "{0} não cria hubs nem pontos de interesse")
    @ValueSource(strings = {"CLIENT_MANAGER", "ADMINISTRATOR"})
    void otherRolesCannotCreateLocations(String role) throws Exception {
        mvc.perform(post("/api/hubs").with(csrf()).with(user("staff").roles(role))
                        .contentType(MediaType.APPLICATION_JSON).content(hubBody(12)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.type").value("urn:marazul:erro:acesso-negado"));
        mvc.perform(post("/api/points-of-interest").with(csrf()).with(user("staff").roles(role))
                        .contentType(MediaType.APPLICATION_JSON).content(pointOfInterestBody()))
                .andExpect(status().isForbidden());
    }

    @Test
    void everyStaffRoleSeesTheNetwork() throws Exception {
        mvc.perform(get("/api/locations").with(user("ana").roles("CLIENT_MANAGER")))
                .andExpect(status().isOk());
    }

    @ParameterizedTest(name = "{0} altera lotação do hub")
    @ValueSource(strings = {"CLIENT_MANAGER", "ADMINISTRATOR"})
    void clientManagerAndAdministratorUpdateHubCapacity(String role) throws Exception {
        postJson("/api/hubs", hubBody(12)).andExpect(status().isCreated());
        PARKED.put(hotel, 10);

        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .patch("/api/hubs/{code}/capacity", hotel)
                        .with(csrf()).with(user("helena").roles(role))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"docks\":10}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.docks").value(10))
                .andExpect(jsonPath("$.freeDocks").value(0));
    }

    @ParameterizedTest(name = "{0} não altera lotação do hub")
    @ValueSource(strings = {"COORDINATOR", "TECHNICIAN"})
    void operatorAndTechnicianCannotUpdateHubCapacity(String role) throws Exception {
        postJson("/api/hubs", hubBody(12)).andExpect(status().isCreated());

        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .patch("/api/hubs/{code}/capacity", hotel)
                        .with(csrf()).with(user("staff").roles(role))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"docks\":10}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void reducingHubCapacityBelowParkedBikesReturns422Br12() throws Exception {
        postJson("/api/hubs", hubBody(12)).andExpect(status().isCreated());
        PARKED.put(hotel, 10);

        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .patch("/api/hubs/{code}/capacity", hotel)
                        .with(csrf()).with(user("helena").roles("CLIENT_MANAGER"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"docks\":8}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.rule").value("BR12"));
    }

    @Test
    void updatingUnknownHubCapacityReturns404() throws Exception {
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .patch("/api/hubs/{code}/capacity", "hub-que-nao-existe")
                        .with(csrf()).with(user("helena").roles("CLIENT_MANAGER"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"docks\":10}"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void updatingHubCapacityWithoutDocksIs400() throws Exception {
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .patch("/api/hubs/{code}/capacity", hotel)
                        .with(csrf()).with(user("helena").roles("CLIENT_MANAGER"))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithAnonymousUser
    void staffCookieWithInvalidGuestBearerStillReadsLocations() throws Exception {
        StaffAccount coordinator = new StaffAccount(UUID.randomUUID(), "rui@marazul.test", "Rui Sampaio", "hash",
                StaffRole.COORDINATOR, true);
        String staffJwt = jwt.issue(coordinator);
        when(staffAccounts.findActive(coordinator.id())).thenReturn(Optional.of(coordinator));
        when(guestLogin.session("token-expirado")).thenReturn(Optional.empty());

        mvc.perform(get("/api/locations")
                        .cookie(new Cookie(IdentityController.AUTH_COOKIE, staffJwt))
                        .header(AUTHORIZATION, "Bearer token-expirado"))
                .andExpect(status().isOk());
    }
}
