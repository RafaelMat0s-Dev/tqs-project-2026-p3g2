package pt.marazul.metrics.api;

import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import pt.marazul.identity.api.IdentityController;
import pt.marazul.identity.application.StaffAccountService;
import pt.marazul.identity.domain.StaffRole;
import pt.marazul.support.TestcontainersConfiguration;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class BusinessMetricsIT {
    private static final String PASSWORD = "uma-palavra-passe-segura";
    private static final String URL = "/api/metrics/business";
    // Fevereiro de 2021: 28 dias, longe dos dados dos outros testes
    private static final String FEBRUARY = "?from=2021-02-01&to=2021-02-28";
    private static final String GUEST = "business-metrics-it";

    @Autowired
    MockMvc mvc;

    @Autowired
    StaffAccountService accounts;

    @Autowired
    JdbcTemplate jdbc;

    @AfterEach
    void cleanUp() {
        jdbc.update("DELETE FROM trip_trip WHERE guest_id = ?", GUEST);
    }

    private Cookie login(StaffRole role) throws Exception {
        String email = role.name().toLowerCase() + "-" + System.nanoTime() + "@marazul.test";
        accounts.create(email, "Helena Gestora", PASSWORD, role);
        return mvc.perform(post("/api/auth/login").with(csrf()).contentType("application/json")
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getCookie(IdentityController.AUTH_COOKIE);
    }

    private void tripStartedAt(String instant) {
        jdbc.update("""
                INSERT INTO trip_trip (id, reservation_id, vehicle_id, vehicle_code, guest_id, started_at, origin_hub_code)
                VALUES (?, ?, ?, 'B-17', ?, ?::timestamptz, 'Hotel Alvina Mar')""",
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), GUEST, instant);
    }

    @Test
    void theManagerSeesTheTripsOfThePeriodAsUsesPerDay() throws Exception {
        // 56 viagens em 28 dias = 2.0 por dia; as duas de fora (fim exato e véspera) não contam
        for (int i = 0; i < 56; i++) {
            tripStartedAt("2021-02-10T10:00:00Z");
        }
        tripStartedAt("2021-03-01T00:00:00Z");
        tripStartedAt("2021-01-31T23:59:59Z");

        String body = mvc.perform(get(URL + FEBRUARY).cookie(login(StaffRole.CLIENT_MANAGER)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.from").value("2021-02-01"))
                .andExpect(jsonPath("$.to").value("2021-02-28"))
                .andExpect(jsonPath("$.days").value(28))
                .andExpect(jsonPath("$.uses").value(56))
                .andExpect(jsonPath("$.ticketsClosed").value(0))
                .andExpect(jsonPath("$.ticketsOnTime").value(0))
                .andExpect(jsonPath("$.ticketsOnTimePercent").doesNotExist())
                .andReturn().getResponse().getContentAsString();

        assertThat(body).contains("\"usesPerDay\":2.0");
        Map<String, Object> json = JsonPath.read(body, "$");
        assertThat(json.keySet()).isEqualTo(Set.of("from", "to", "days", "uses", "usesPerDay", "ticketsClosed",
                "ticketsOnTime", "ticketsOnTimePercent"));
    }

    @Test
    void aPeriodWithoutTripsHasZeroUses() throws Exception {
        mvc.perform(get(URL + FEBRUARY).cookie(login(StaffRole.ADMINISTRATOR))).andExpect(status().isOk())
                .andExpect(jsonPath("$.uses").value(0)).andExpect(jsonPath("$.usesPerDay").value(0.0));
    }

    @Test
    void theDayIsLisbonTimeNotUtc() throws Exception {
        // Em fevereiro Lisboa == UTC; em julho a meia-noite de Lisboa é 23:00 UTC da véspera
        tripStartedAt("2021-06-30T23:30:00Z");
        tripStartedAt("2021-06-30T22:59:00Z");

        mvc.perform(get(URL + "?from=2021-07-01&to=2021-07-01").cookie(login(StaffRole.COORDINATOR)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.uses").value(1));
    }

    @Test
    void technicianIsForbidden() throws Exception {
        mvc.perform(get(URL + FEBRUARY).cookie(login(StaffRole.TECHNICIAN))).andExpect(status().isForbidden());
    }

    @Test
    void withoutSessionIsUnauthorized() throws Exception {
        mvc.perform(get(URL + FEBRUARY)).andExpect(status().isUnauthorized());
    }

    @Test
    void fromAfterToIsUnprocessable() throws Exception {
        mvc.perform(get(URL + "?from=2021-03-01&to=2021-02-01").cookie(login(StaffRole.CLIENT_MANAGER)))
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.rule").value("PERIOD"));
    }

    @Test
    void missingDatesAreBadRequests() throws Exception {
        mvc.perform(get(URL + "?from=2021-02-01").cookie(login(StaffRole.CLIENT_MANAGER)))
                .andExpect(status().isBadRequest());
    }
}
