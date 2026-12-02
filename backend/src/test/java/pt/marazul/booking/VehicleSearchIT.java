package pt.marazul.booking;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import pt.marazul.contract.api.ContractFacade;
import pt.marazul.fleet.api.FleetApi;
import pt.marazul.fleet.api.VehicleView;
import pt.marazul.identity.application.GuestSession;
import pt.marazul.identity.application.TokenIssuer;
import pt.marazul.support.HubFixtures;
import pt.marazul.support.TestcontainersConfiguration;

import java.time.Clock;
import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class VehicleSearchIT {
    @Autowired MockMvc mvc;
    @Autowired FleetApi fleet;
    @Autowired ApplicationEventPublisher events;
    @Autowired ContractFacade contract;
    @Autowired TokenIssuer tokens;
    @Autowired Clock clock;

    private String marta() {
        GuestSession session = new GuestSession(UUID.randomUUID(), "Marta", clock.instant().plus(Duration.ofHours(1)));
        return "Bearer " + tokens.issue(session);
    }

    @Test
    void withoutAGuestSessionTheSearchIsRefused() throws Exception {
        mvc.perform(get("/api/hubs/{hub}/vehicles", HubFixtures.uniqueHub("Hotel Alvina Mar")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void anExpiredGuestSessionIsRefused() throws Exception {
        GuestSession expired = new GuestSession(UUID.randomUUID(), "Marta", clock.instant().minusSeconds(1));

        mvc.perform(get("/api/hubs/{hub}/vehicles", HubFixtures.uniqueHub("Hotel Alvina Mar"))
                        .header(AUTHORIZATION, "Bearer " + tokens.issue(expired)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void theMinimumBatteryComesFromContractV1() {
        assertThat(contract.current().minimumBatteryPercentage()).isEqualTo(25);
    }

    @ParameterizedTest(name = "bateria {0} % aparece = {1}")
    @CsvSource({"24, 0", "25, 1", "26, 1"})
    void theBatteryBoundaryOfTheContractDecidesWhatTheGuestSees(int battery, int expected) throws Exception {
        String hub = HubFixtures.uniqueHub("Hotel Alvina Mar");
        HubFixtures.availableBike(fleet, events, hub, "E_BIKE", battery);

        mvc.perform(get("/api/hubs/{hub}/vehicles", hub).header(AUTHORIZATION, marta()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(expected));
    }

    @Test
    void bikesInMaintenanceDisabledOrWithoutReadingsDoNotAppear() throws Exception {
        String hub = HubFixtures.uniqueHub("Hotel Alvina Mar");
        VehicleView maintenance = HubFixtures.availableBike(fleet, events, hub, "E_BIKE", 80);
        fleet.sendToMaintenance(maintenance.id());
        VehicleView disabled = HubFixtures.availableBike(fleet, events, hub, "E_BIKE", 80);
        fleet.deactivate(disabled.id());
        VehicleView noReading = HubFixtures.registerActive(fleet, hub, "E_BIKE");
        VehicleView available = HubFixtures.availableBike(fleet, events, hub, "E_BIKE", 80);

        mvc.perform(get("/api/hubs/{hub}/vehicles", hub).header(AUTHORIZATION, marta()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].code", contains(available.code())))
                .andExpect(jsonPath("$[*].code", not(hasItem(maintenance.code()))))
                .andExpect(jsonPath("$[*].code", not(hasItem(disabled.code()))))
                .andExpect(jsonPath("$[*].code", not(hasItem(noReading.code()))));
    }

    @Test
    void theTypeFilterKeepsOnlyTheChosenType() throws Exception {
        String hub = HubFixtures.uniqueHub("Hotel Alvina Mar");
        HubFixtures.availableBike(fleet, events, hub, "ELECTRIC", 70);
        HubFixtures.availableBike(fleet, events, hub, "CARGO", 70);

        mvc.perform(get("/api/hubs/{hub}/vehicles", hub).header(AUTHORIZATION, marta()).param("type", "ELECTRIC"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[*].type", everyItem(is("ELECTRIC"))));
    }

    @Test
    void bikesFromAnotherHubDoNotAppear() throws Exception {
        String hub = HubFixtures.uniqueHub("Hotel Alvina Mar");
        HubFixtures.availableBike(fleet, events, HubFixtures.uniqueHub("São Brás"), "E_BIKE", 90);

        mvc.perform(get("/api/hubs/{hub}/vehicles", hub).header(AUTHORIZATION, marta()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void aReservedBikeLeavesTheSearch() throws Exception {
        String hub = HubFixtures.uniqueHub("Hotel Alvina Mar");
        VehicleView bike = HubFixtures.availableBike(fleet, events, hub, "E_BIKE", 90);
        fleet.markReserved(bike.id());

        mvc.perform(get("/api/hubs/{hub}/vehicles", hub).header(AUTHORIZATION, marta()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }
}
