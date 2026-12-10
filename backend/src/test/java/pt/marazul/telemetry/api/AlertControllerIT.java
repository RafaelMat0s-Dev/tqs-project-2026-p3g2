package pt.marazul.telemetry.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.Cookie;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import pt.marazul.identity.api.IdentityController;
import pt.marazul.identity.application.CodeHasher;
import pt.marazul.identity.application.GuestDirectory;
import pt.marazul.identity.application.StaffAccountService;
import pt.marazul.identity.domain.Guest;
import pt.marazul.identity.domain.StaffRole;
import pt.marazul.identity.domain.Stay;
import pt.marazul.support.TestcontainersConfiguration;
import pt.marazul.telemetry.application.AlertRepository;
import pt.marazul.telemetry.domain.Alert;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class AlertControllerIT {
    private static final String PASSWORD = "uma-palavra-passe-segura";

    @Autowired
    MockMvc mvc;

    @Autowired
    StaffAccountService accounts;

    @Autowired
    AlertRepository alerts;

    @Autowired
    GuestDirectory directory;

    @Autowired
    CodeHasher hasher;

    @Autowired
    Clock clock;

    private String lastEmail;

    private Cookie sessionOf(StaffRole role) throws Exception {
        lastEmail = role.name().toLowerCase() + "-" + System.nanoTime() + "@marazul.test";
        accounts.create(lastEmail, "Rui Sampaio", PASSWORD, role);
        MvcResult login = mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + lastEmail + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andExpect(cookie().exists(IdentityController.AUTH_COOKIE))
                .andReturn();
        return login.getResponse().getCookie(IdentityController.AUTH_COOKIE);
    }

    private String guestBearer() throws Exception {
        var now = clock.instant();
        var stay = new Stay(UUID.randomUUID(), "ref-" + UUID.randomUUID(), now.minus(Duration.ofDays(1)),
                now.plus(Duration.ofDays(7)));
        directory.save(stay);
        String code = "CODE-" + UUID.randomUUID();
        directory.save(new Guest(UUID.randomUUID(), stay.id(), "marta-" + UUID.randomUUID(), "Marta",
                LocalDate.of(1990, 4, 12), hasher.hash(code), null, null));
        MvcResult login = mvc.perform(post("/api/auth/guest").with(csrf())
                        .header("X-Forwarded-For", "192.0.2." + ThreadLocalRandom.current().nextInt(1, 250))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"code\":\"" + code + "\"}"))
                .andExpect(status().isOk()).andReturn();
        return com.jayway.jsonpath.JsonPath.read(login.getResponse().getContentAsString(), "$.token");
    }

    private Alert newAlert() {
        String code = "B-" + ThreadLocalRandom.current().nextInt(100, 1000) + "-" + System.nanoTime();
        return alerts.openIfNone(Alert.open(UUID.randomUUID(), code, "sao-bras", clock.instant().minusSeconds(1)))
                .orElseThrow();
    }

    @ParameterizedTest
    @EnumSource(value = StaffRole.class, names = {"COORDINATOR", "TECHNICIAN"})
    void coordinatorAndTechnicianListOpenAlerts(StaffRole role) throws Exception {
        Alert alert = newAlert();

        mvc.perform(get("/api/alerts").cookie(sessionOf(role))).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id=='" + alert.id() + "')].vehicleCode").value(alert.vehicleCode()))
                .andExpect(jsonPath("$[?(@.id=='" + alert.id() + "')].hubId").value("sao-bras"))
                .andExpect(jsonPath("$[?(@.id=='" + alert.id() + "')].severity").value("CRITICAL"));
    }

    @Test
    void listWithoutSessionIs401() throws Exception {
        mvc.perform(get("/api/alerts")).andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @EnumSource(value = StaffRole.class, names = {"ADMINISTRATOR", "CLIENT_MANAGER"})
    void otherStaffRolesCannotList(StaffRole role) throws Exception {
        mvc.perform(get("/api/alerts").cookie(sessionOf(role))).andExpect(status().isForbidden());
    }

    @Test
    void guestBearerIsNotAcceptedOnAlerts401() throws Exception {
        // O Bearer de hóspede só é aceite nas rotas de guestBearerRequests(); aqui o hóspede fica anónimo.
        mvc.perform(get("/api/alerts").header("Authorization", "Bearer " + guestBearer()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void coordinatorAcknowledgesRecordingWhoAndTheAlertLeavesTheList() throws Exception {
        Alert alert = newAlert();
        Cookie coordinator = sessionOf(StaffRole.COORDINATOR);

        mvc.perform(patch("/api/alerts/" + alert.id() + "/ack").with(csrf()).cookie(coordinator))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(alert.id().toString()))
                .andExpect(jsonPath("$.acknowledgedBy").value(lastEmail))
                .andExpect(jsonPath("$.acknowledgedAt").isNotEmpty());

        MvcResult list = mvc.perform(get("/api/alerts").cookie(coordinator)).andExpect(status().isOk()).andReturn();
        assertThat(list.getResponse().getContentAsString()).doesNotContain(alert.id().toString());
    }

    @Test
    void secondAcknowledgementIs409ProblemDetailWithRule() throws Exception {
        Alert alert = newAlert();
        Cookie coordinator = sessionOf(StaffRole.COORDINATOR);
        mvc.perform(patch("/api/alerts/" + alert.id() + "/ack").with(csrf()).cookie(coordinator))
                .andExpect(status().isOk());

        mvc.perform(patch("/api/alerts/" + alert.id() + "/ack").with(csrf()).cookie(coordinator))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.rule").value("ALERT_ACKNOWLEDGED"))
                .andExpect(jsonPath("$.detail").value("O alerta já foi confirmado."));
    }

    @Test
    void unknownAlertIs404ProblemDetail() throws Exception {
        mvc.perform(patch("/api/alerts/" + UUID.randomUUID() + "/ack").with(csrf())
                        .cookie(sessionOf(StaffRole.COORDINATOR)))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @ParameterizedTest
    @EnumSource(value = StaffRole.class, names = {"TECHNICIAN", "ADMINISTRATOR", "CLIENT_MANAGER"})
    void rolesOtherThanCoordinatorCannotAcknowledgeAndTheAlertStaysOpen(StaffRole role) throws Exception {
        Alert alert = newAlert();

        mvc.perform(patch("/api/alerts/" + alert.id() + "/ack").with(csrf()).cookie(sessionOf(role)))
                .andExpect(status().isForbidden());

        assertThat(alerts.findById(alert.id()).orElseThrow().isOpen()).isTrue();
    }

    @Test
    void acknowledgeWithoutSessionIs401() throws Exception {
        mvc.perform(patch("/api/alerts/" + newAlert().id() + "/ack").with(csrf()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void acknowledgeWithoutCsrfTokenIs403AndTheAlertStaysOpen() throws Exception {
        Alert alert = newAlert();

        mvc.perform(patch("/api/alerts/" + alert.id() + "/ack").cookie(sessionOf(StaffRole.COORDINATOR)))
                .andExpect(status().isForbidden());

        assertThat(alerts.findById(alert.id()).orElseThrow().isOpen()).isTrue();
    }
}
