package pt.marazul.fleet.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.regex.Pattern;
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
    private static final Pattern AVAILABLE = Pattern.compile("^marazul_fleet_vehicles\\{[^}]*status=\"AVAILABLE\"[^}]*} (\\S+)$",
            Pattern.MULTILINE);
    private static final Pattern LOW_BATTERY = Pattern.compile("^marazul_fleet_vehicles_low_battery(\\{[^}]*})? (\\S+)$",
            Pattern.MULTILINE);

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

    @Test
    void prometheusExposesFleetGaugesWithoutHubOrVehicleLabels() throws Exception {
        String hub = HubFixtures.uniqueHub("Hotel Alvina Mar");
        HubFixtures.availableBike(fleet, events, hub, "E_BIKE", 24);

        String body = scrape();

        var available = AVAILABLE.matcher(body);
        assertThat(available.find()).isTrue();
        assertThat(Double.parseDouble(available.group(1))).isGreaterThanOrEqualTo(1.0);
        var low = LOW_BATTERY.matcher(body);
        assertThat(low.find()).isTrue();
        assertThat(Double.parseDouble(low.group(2))).isGreaterThanOrEqualTo(1.0);
        assertThat(body).doesNotContain(hub).doesNotContainPattern("marazul_fleet_vehicles\\{[^}]*(hub|code)=");
    }
}
