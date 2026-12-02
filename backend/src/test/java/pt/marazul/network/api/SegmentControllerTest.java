package pt.marazul.network.api;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import pt.marazul.identity.application.GuestLoginService;
import pt.marazul.identity.application.JwtService;
import pt.marazul.identity.application.StaffAccountService;
import pt.marazul.identity.infrastructure.SecurityConfiguration;
import pt.marazul.network.application.ConsumptionRatesPort;
import pt.marazul.network.application.InMemorySegments;
import pt.marazul.network.application.SegmentRepository;
import pt.marazul.network.application.SegmentService;
import pt.marazul.network.domain.ConsumptionRates;
import pt.marazul.shared.api.ApiExceptionHandler;

import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(SegmentController.class)
@Import({SecurityConfiguration.class, JwtService.class, ApiExceptionHandler.class, SegmentService.class,
        SegmentControllerTest.Fixtures.class})
@WithMockUser(roles = "COORDINATOR")
class SegmentControllerTest {
    @TestConfiguration(proxyBeanMethods = false)
    static class Fixtures {
        @Bean
        SegmentRepository segmentRepository() {
            return new InMemorySegments();
        }

        @Bean
        ConsumptionRatesPort consumptionRates() {
            return () -> new ConsumptionRates(150, 6);
        }
    }

    @Autowired
    MockMvc mvc;

    @MockitoBean
    StaffAccountService staffAccounts;

    @MockitoBean
    GuestLoginService guestLogin;

    private final String hotel = "hotel-" + UUID.randomUUID();
    private final String beach = "praia-" + UUID.randomUUID();

    private String body(int distance, int climb, int descent) {
        return "{\"fromCode\":\"" + hotel + "\",\"toCode\":\"" + beach + "\",\"distanceMeters\":" + distance
                + ",\"climbMeters\":" + climb + ",\"descentMeters\":" + descent + "}";
    }

    private ResultActions register(String json) throws Exception {
        return mvc.perform(post("/api/segments").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    @Test
    void theOperatorRegistersASegmentAndSeesItsConsumption() throws Exception {
        register(body(7000, 60, 10))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fromCode").value(hotel))
                .andExpect(jsonPath("$.toCode").value(beach))
                .andExpect(jsonPath("$.distanceMeters").value(7000))
                .andExpect(jsonPath("$.climbMeters").value(60))
                .andExpect(jsonPath("$.descentMeters").value(10))
                .andExpect(jsonPath("$.consumptionPp").value(14.1));
    }

    @Test
    void theInverseSegmentSwapsClimbAndDescent() throws Exception {
        register(body(7000, 60, 10)).andExpect(status().isCreated());

        mvc.perform(get("/api/segments/" + beach + "/" + hotel))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.climbMeters").value(10))
                .andExpect(jsonPath("$.descentMeters").value(60))
                .andExpect(jsonPath("$.consumptionPp").value(11.1));
    }

    @Test
    void theSameSegmentTwiceIs409() throws Exception {
        register(body(7000, 60, 10)).andExpect(status().isCreated());

        register(body(7000, 60, 10))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.rule").value(SegmentService.SEGMENT_EXISTS))
                .andExpect(jsonPath("$.instance").value("/api/segments"));
    }

    @Test
    void aSegmentWithoutDistanceIs422WithBr2() throws Exception {
        register(body(0, 60, 10))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.rule").value("BR2"));
    }

    @Test
    void aMissingFieldIs400() throws Exception {
        register(body(7000, 60, 10).replace(",\"climbMeters\":60", "")).andExpect(status().isBadRequest());
    }

    @Test
    void anUnknownSegmentIs404() throws Exception {
        mvc.perform(get("/api/segments/" + hotel + "/" + beach))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void theAdministratorAlsoRegistersSegments() throws Exception {
        mvc.perform(post("/api/segments").with(csrf()).with(user("sofia").roles("ADMINISTRATOR"))
                        .contentType(MediaType.APPLICATION_JSON).content(body(7000, 60, 10)))
                .andExpect(status().isCreated());
    }

    @ParameterizedTest
    @ValueSource(strings = {"TECHNICIAN", "CLIENT_MANAGER"})
    void otherRolesCannotRegisterSegments(String role) throws Exception {
        mvc.perform(post("/api/segments").with(csrf()).with(user("staff").roles(role))
                        .contentType(MediaType.APPLICATION_JSON).content(body(7000, 60, 10)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.type").value("urn:marazul:erro:acesso-negado"));
    }
}
