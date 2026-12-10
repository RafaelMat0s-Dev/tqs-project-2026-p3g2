package pt.marazul.contract.infrastructure;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import pt.marazul.support.TestcontainersConfiguration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class ContractPublicationMetricsIT {
    private static final String PUBLISHED_LINE =
            "marazul_contract_publications_total{result=\"published\",rule=\"none\"}";
    private static final String REJECTED_LINE =
            "marazul_contract_publications_total{result=\"rejected\",rule=\"BR10\"}";
    private static final String BODY = "{\"effectiveFrom\":\"%s\",\"unlockFeeCents\":100,\"perMinuteCents\":8,"
            + "\"depositCents\":2500,\"surchargePerMinuteCents\":10,\"surchargeToleranceMinutes\":5,"
            + "\"surchargeCapCents\":2500,\"slaCriticalHours\":4,\"slaNormalHours\":24,\"slaPlannedHours\":72,"
            + "\"minimumBatteryPercentage\":25,\"pickupWindowMinutes\":15,\"maxDurationMinutes\":240,\"minimumAge\":16,\"adultAge\":18,"
            + "\"consumptionHundredthsPerKm\":150,\"consumptionHundredthsPerClimbMeter\":6,"
            + "\"autonomyMarginTenthsPp\":150,\"returnDeadline\":\"18:00\",\"roundTripSpeedKmh\":15}";

    @Autowired
    MockMvc mvc;

    @Test
    void aPublishedVersionAppearsInPrometheusWithoutARule() throws Exception {
        publish("2100-01-01T00:00:00Z").andExpect(status().isCreated());

        assertThat(prometheus()).contains(PUBLISHED_LINE);
    }

    @Test
    void aRejectedPublicationAppearsInPrometheusWithItsRule() throws Exception {
        publish("2000-01-01T00:00:00Z").andExpect(status().isUnprocessableContent());

        assertThat(prometheus()).contains(REJECTED_LINE);
    }

    private ResultActions publish(String effectiveFrom) throws Exception {
        return mvc.perform(put("/api/contract").with(csrf()).with(user("sofia").roles("ADMINISTRATOR"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(BODY.formatted(effectiveFrom)));
    }

    private String prometheus() throws Exception {
        return mvc.perform(get("/actuator/prometheus")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }
}
