package pt.marazul.fleet.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import pt.marazul.fleet.api.FleetApi;
import pt.marazul.support.HubFixtures;
import pt.marazul.support.TestcontainersConfiguration;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class FleetMetricsIT {
    private static final String VEHICLES_SERIES = "marazul_fleet_vehicles{";
    private static final String LOW_BATTERY_SERIES = "marazul_fleet_vehicles_low_battery";
    private static final String AVAILABLE_LABEL = "status=\"AVAILABLE\"";

    @Autowired
    MockMvc mvc;

    @Autowired
    FleetApi fleet;

    @Autowired
    ApplicationEventPublisher events;

    private String scrape() throws Exception {
        return mvc.perform(get("/actuator/prometheus")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private static double gaugeValue(String body, String seriesPrefix, String requiredLabel) {
        String line = body.lines()
                .filter(candidate -> candidate.startsWith(seriesPrefix) && candidate.contains(requiredLabel))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Série em falta: " + seriesPrefix + requiredLabel));
        return Double.parseDouble(line.substring(line.lastIndexOf(' ') + 1));
    }

    @Test
    void prometheusExposesFleetGaugesWithoutHubOrVehicleLabels() throws Exception {
        String hub = HubFixtures.uniqueHub("Hotel Alvina Mar");
        HubFixtures.availableBike(fleet, events, hub, "E_BIKE", 24);

        String body = await().atMost(Duration.ofSeconds(15)).pollInterval(Duration.ofSeconds(1))
                .until(this::scrape, scraped -> gaugeValue(scraped, VEHICLES_SERIES, AVAILABLE_LABEL) >= 1.0
                        && gaugeValue(scraped, LOW_BATTERY_SERIES, "") >= 1.0);

        assertThat(body).doesNotContain(hub).doesNotContainPattern("marazul_fleet_vehicles\\{[^}]*(hub|code)=");
    }
}
