package pt.marazul.telemetry.api;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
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
import pt.marazul.identity.application.GuestLoginService;
import pt.marazul.identity.application.JwtService;
import pt.marazul.identity.application.StaffAccountService;
import pt.marazul.identity.infrastructure.SecurityConfiguration;
import pt.marazul.shared.api.ApiExceptionHandler;
import pt.marazul.telemetry.application.AlertRepository;
import pt.marazul.telemetry.application.AlertService;
import pt.marazul.telemetry.application.ShockEvents;
import pt.marazul.telemetry.domain.Alert;

@WebMvcTest(AlertController.class)
@Import({SecurityConfiguration.class, ApiExceptionHandler.class, AlertControllerTest.Wiring.class})
@WithMockUser(username = "rui@marazul.test", roles = "COORDINATOR")
class AlertControllerTest {
    private static final UUID ID = UUID.fromString("0b1c2d3e-0000-4000-8000-0000000000b7");
    private static final Instant DETECTED = Instant.parse("2026-11-20T14:31:07Z");
    private static final Instant NOW = Instant.parse("2026-11-20T14:32:00Z");

    @TestConfiguration
    static class Wiring {
        @Bean
        AlertService alertService(AlertRepository repository) {
            return new AlertService(repository, alert -> { }, Clock.fixed(NOW, ZoneOffset.UTC));
        }
    }

    @Autowired
    MockMvc mvc;

    @MockitoBean
    AlertRepository alerts;

    @MockitoBean
    JwtService jwt;

    @MockitoBean
    StaffAccountService staffAccounts;

    @MockitoBean
    GuestLoginService guestLogin;

    private static Alert open() {
        return Alert.open(ID, "B-17", "sao-bras", DETECTED);
    }

    @Test
    void listReturnsOpenAlertsAsCriticalViews() throws Exception {
        when(alerts.findOpen()).thenReturn(List.of(open()));

        mvc.perform(get("/api/alerts")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(ID.toString()))
                .andExpect(jsonPath("$[0].vehicleCode").value("B-17"))
                .andExpect(jsonPath("$[0].hubId").value("sao-bras"))
                .andExpect(jsonPath("$[0].severity").value("CRITICAL"))
                .andExpect(jsonPath("$[0].detectedAt").value("2026-11-20T14:31:07Z"))
                .andExpect(jsonPath("$[0].acknowledgedBy").value(org.hamcrest.Matchers.nullValue()));
    }

    @Test
    @WithMockUser(username = "tech@marazul.test", roles = "TECHNICIAN")
    void technicianCanList() throws Exception {
        when(alerts.findOpen()).thenReturn(List.of());

        mvc.perform(get("/api/alerts")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void ackUsesTheAuthenticatedUserAndReturnsTheConfirmedView() throws Exception {
        when(alerts.findById(ID)).thenReturn(Optional.of(open()));
        when(alerts.acknowledge(ID, "rui@marazul.test", NOW)).thenReturn(true);

        mvc.perform(patch("/api/alerts/" + ID + "/ack").with(csrf())).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ID.toString()))
                .andExpect(jsonPath("$.acknowledgedBy").value("rui@marazul.test"))
                .andExpect(jsonPath("$.acknowledgedAt").value("2026-11-20T14:32:00Z"));
    }

    @Test
    void ackOfUnknownAlertIs404ProblemDetailWithoutRule() throws Exception {
        when(alerts.findById(ID)).thenReturn(Optional.empty());

        mvc.perform(patch("/api/alerts/" + ID + "/ack").with(csrf())).andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.rule").doesNotExist());
    }

    @Test
    void ackOfAlreadyAcknowledgedAlertIs409ProblemDetailWithRule() throws Exception {
        when(alerts.findById(ID)).thenReturn(Optional.of(open().acknowledge("duarte@marazul.test", DETECTED)));

        mvc.perform(patch("/api/alerts/" + ID + "/ack").with(csrf())).andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.rule").value("ALERT_ACKNOWLEDGED"))
                .andExpect(jsonPath("$.detail").value("O alerta já foi confirmado."));
    }

    @Test
    void ackLostRaceIs409WithRule() throws Exception {
        when(alerts.findById(ID)).thenReturn(Optional.of(open()));
        when(alerts.acknowledge(any(), any(), any())).thenReturn(false);

        mvc.perform(patch("/api/alerts/" + ID + "/ack").with(csrf())).andExpect(status().isConflict())
                .andExpect(jsonPath("$.rule").value("ALERT_ACKNOWLEDGED"));
    }

    @Test
    void idThatIsNotAUuidIs400() throws Exception {
        mvc.perform(patch("/api/alerts/B-17/ack").with(csrf())).andExpect(status().isBadRequest());

        verifyNoInteractions(alerts);
    }

    @ParameterizedTest
    @ValueSource(strings = {"TECHNICIAN", "ADMINISTRATOR", "CLIENT_MANAGER"})
    void rolesOtherThanCoordinatorCannotAck(String role) throws Exception {
        mvc.perform(patch("/api/alerts/" + ID + "/ack").with(csrf()).with(user("x").roles(role)))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        verify(alerts, never()).acknowledge(any(), any(), any());
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMINISTRATOR", "CLIENT_MANAGER", "GUEST"})
    void rolesOtherThanCoordinatorAndTechnicianCannotList(String role) throws Exception {
        mvc.perform(get("/api/alerts").with(user("x").roles(role))).andExpect(status().isForbidden());

        verify(alerts, never()).findOpen();
    }

    @Test
    void withoutSessionIs401() throws Exception {
        mvc.perform(get("/api/alerts").with(anonymous())).andExpect(status().isUnauthorized());
        mvc.perform(patch("/api/alerts/" + ID + "/ack").with(csrf()).with(anonymous()))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(alerts);
    }

    @Test
    void patchWithoutCsrfTokenIs403AndConfirmsNothing() throws Exception {
        mvc.perform(patch("/api/alerts/" + ID + "/ack")).andExpect(status().isForbidden());

        verify(alerts, never()).acknowledge(any(), any(), any());
    }
}
