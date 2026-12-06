package pt.marazul.metrics.api;

import com.jayway.jsonpath.JsonPath;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import pt.marazul.identity.api.IdentityController;
import pt.marazul.identity.application.StaffAccountService;
import pt.marazul.identity.domain.StaffRole;
import pt.marazul.metrics.application.TechnicalMetricsService;
import pt.marazul.support.TestcontainersConfiguration;

import java.time.Duration;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class TechnicalMetricsIT {
    private static final String PASSWORD = "uma-palavra-passe-segura";
    private static final String URL = "/api/metrics/technical";

    @Autowired
    MockMvc mvc;

    @Autowired
    StaffAccountService accounts;

    @Autowired
    MeterRegistry registry;

    @Autowired
    TechnicalMetricsService metrics;

    private Cookie login(StaffRole role) throws Exception {
        String email = role.name().toLowerCase() + "-" + System.nanoTime() + "@marazul.test";
        accounts.create(email, "Helena Gestora", PASSWORD, role);
        return mvc.perform(post("/api/auth/login").with(csrf()).contentType("application/json")
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getCookie(IdentityController.AUTH_COOKIE);
    }

    private void recordHttp(String outcome, String status, int times) {
        Timer timer = Timer.builder("http.server.requests").publishPercentileHistogram()
                .tags("exception", "None", "method", "GET", "outcome", outcome, "status", status,
                        "uri", "/api/it-metrics").register(registry);
        for (int i = 0; i < times; i++) {
            timer.record(Duration.ofMillis(120));
        }
    }

    @Test
    void staffSeeTheSampledMetricsAndTheDelayIsFlagged() throws Exception {
        recordHttp("SUCCESS", "200", 50);
        recordHttp("SERVER_ERROR", "500", 5);
        Timer delay = registry.timer("marazul.telemetry.delay");
        for (int i = 0; i < 5000; i++) {
            delay.record(Duration.ofSeconds(6));
        }
        metrics.sample();

        String body = mvc.perform(get(URL).cookie(login(StaffRole.CLIENT_MANAGER))).andExpect(status().isOk())
                .andExpect(jsonPath("$.telemetryDelayAboveLimit").value(true))
                .andExpect(jsonPath("$.requests").isNumber())
                .andExpect(jsonPath("$.latencyP95Millis").isNumber())
                .andExpect(jsonPath("$.serverErrorPercent").isNumber())
                .andReturn().getResponse().getContentAsString();
        // o p95 sai do limite superior do balde do histograma, por isso 6 s gravados aparecem como o balde seguinte
        Number delaySeconds = JsonPath.read(body, "$.telemetryDelayP95Seconds");
        assertThat(delaySeconds.doubleValue()).isBetween(6.0, 8.0);
        mvc.perform(get(URL).cookie(login(StaffRole.ADMINISTRATOR))).andExpect(status().isOk());
        mvc.perform(get(URL).cookie(login(StaffRole.COORDINATOR))).andExpect(status().isOk());
    }

    @Test
    void technicianIsForbidden() throws Exception {
        mvc.perform(get(URL).cookie(login(StaffRole.TECHNICIAN))).andExpect(status().isForbidden());
    }

    @Test
    void withoutSessionIsUnauthorized() throws Exception {
        mvc.perform(get(URL)).andExpect(status().isUnauthorized());
    }
}
