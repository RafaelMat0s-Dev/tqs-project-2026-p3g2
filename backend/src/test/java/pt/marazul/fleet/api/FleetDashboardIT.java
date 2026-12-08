package pt.marazul.fleet.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import pt.marazul.contract.api.ContractFacade;
import pt.marazul.identity.api.IdentityController;
import pt.marazul.identity.application.StaffAccountService;
import pt.marazul.identity.domain.StaffRole;
import pt.marazul.support.HubFixtures;
import pt.marazul.support.TestcontainersConfiguration;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class FleetDashboardIT {
    private static final String PASSWORD = "uma-palavra-passe-segura";

    @Autowired
    MockMvc mvc;

    @Autowired
    StaffAccountService accounts;

    @Autowired
    FleetApi fleet;

    @Autowired
    ApplicationEventPublisher events;

    @Autowired
    ContractFacade contract;

    private Cookie sessionOf(StaffRole role, String name) throws Exception {
        String email = role.name().toLowerCase() + "-" + System.nanoTime() + "@marazul.test";
        accounts.create(email, name, PASSWORD, role);
        return mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getCookie(IdentityController.AUTH_COOKIE);
    }

    @Test
    void helenaIsForbiddenFromTheFleetPanelAndItsThreshold() throws Exception {
        Cookie helena = sessionOf(StaffRole.CLIENT_MANAGER, "Helena Quaresma");

        for (String path : List.of("/api/vehicles", "/api/vehicles?lowBattery=true",
                "/api/vehicles/low-battery-threshold")) {
            mvc.perform(get(path).cookie(helena))
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.type").value("urn:marazul:erro:acesso-negado"));
        }
    }

    @Test
    void administratorIsForbiddenFromTheFleetPanel() throws Exception {
        Cookie sofia = sessionOf(StaffRole.ADMINISTRATOR, "Sofia Antunes");

        mvc.perform(get("/api/vehicles").cookie(sofia)).andExpect(status().isForbidden());
    }

    @ParameterizedTest
    @EnumSource(value = StaffRole.class, names = {"COORDINATOR", "TECHNICIAN"})
    void fleetRolesFilterByLowBatteryWithTheContractMinimum(StaffRole role) throws Exception {
        Cookie session = sessionOf(role, "Rui Sampaio");
        int minimum = contract.current().minimumBatteryPercentage();
        String hub = HubFixtures.uniqueHub("Hotel Alvina Mar");
        VehicleView below = HubFixtures.availableBike(fleet, events, hub, "E_BIKE", minimum - 1);
        VehicleView atMinimum = HubFixtures.availableBike(fleet, events, hub, "E_BIKE", minimum);

        String all = mvc.perform(get("/api/vehicles").cookie(session).param("hub", hub))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(JsonPath.<List<String>>read(all, "$[*].code"))
                .containsExactlyInAnyOrder(below.code(), atMinimum.code());

        mvc.perform(get("/api/vehicles").cookie(session).param("hub", hub).param("lowBattery", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].code").value(below.code()))
                .andExpect(jsonPath("$[0].batteryPercentage").value(minimum - 1))
                .andExpect(jsonPath("$[0].baseHubCode").value(hub))
                .andExpect(jsonPath("$[0].status").value("AVAILABLE"));

        mvc.perform(get("/api/vehicles/low-battery-threshold").cookie(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.minimumBatteryPercentage").value(minimum));
    }

    @Test
    void withoutSessionTheThresholdIs401() throws Exception {
        mvc.perform(get("/api/vehicles/low-battery-threshold")).andExpect(status().isUnauthorized());
    }
}
