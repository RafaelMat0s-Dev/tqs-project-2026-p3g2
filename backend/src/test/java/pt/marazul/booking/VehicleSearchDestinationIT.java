package pt.marazul.booking;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import pt.marazul.fleet.api.FleetApi;
import pt.marazul.fleet.api.VehicleView;
import pt.marazul.identity.application.GuestSession;
import pt.marazul.identity.application.TokenIssuer;
import pt.marazul.network.application.SegmentService;
import pt.marazul.network.domain.Segment;
import pt.marazul.support.HubFixtures;
import pt.marazul.support.TestcontainersConfiguration;

import java.time.Clock;
import java.time.Duration;
import java.util.UUID;

import static org.hamcrest.Matchers.contains;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class VehicleSearchDestinationIT {
    @Autowired MockMvc mvc;
    @Autowired FleetApi fleet;
    @Autowired ApplicationEventPublisher events;
    @Autowired SegmentService segments;
    @Autowired TokenIssuer tokens;
    @Autowired Clock clock;

    private String marta() {
        GuestSession session = new GuestSession(UUID.randomUUID(), "Marta", clock.instant().plus(Duration.ofHours(1)));
        return "Bearer " + tokens.issue(session);
    }

    /** Hotel -> Praia: 7 km e 60 m de subida = 14,1 pp (mínimo 30 %); inverso 11,1 pp (mínimo 27 %). */
    private String[] hotelAndPraia() {
        String hotel = HubFixtures.uniqueHub("Hotel Alvina Mar");
        String praia = HubFixtures.uniqueHub("Praia da Ribeira");
        segments.register(new Segment(hotel, praia, 7000, 60, 10));
        return new String[] {hotel, praia};
    }

    @Test
    void onlyTheBikeWithEnoughChargeForTheRouteAppears() throws Exception {
        String[] hubs = hotelAndPraia();
        HubFixtures.availableBike(fleet, events, hubs[0], "E_BIKE", 29);
        VehicleView enough = HubFixtures.availableBike(fleet, events, hubs[0], "E_BIKE", 30);

        mvc.perform(get("/api/hubs/{hub}/vehicles", hubs[0]).param("destino", hubs[1]).header(AUTHORIZATION, marta()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].code", contains(enough.code())));
    }

    @Test
    void withoutADestinationBothBikesAppear() throws Exception {
        String[] hubs = hotelAndPraia();
        HubFixtures.availableBike(fleet, events, hubs[0], "E_BIKE", 29);
        HubFixtures.availableBike(fleet, events, hubs[0], "E_BIKE", 30);

        mvc.perform(get("/api/hubs/{hub}/vehicles", hubs[0]).header(AUTHORIZATION, marta()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void aDestinationWithoutASegmentAnswersAnEmptyList() throws Exception {
        String hub = HubFixtures.uniqueHub("Hotel Alvina Mar");
        HubFixtures.availableBike(fleet, events, hub, "E_BIKE", 100);

        mvc.perform(get("/api/hubs/{hub}/vehicles", hub).param("destino", HubFixtures.uniqueHub("São Brás"))
                        .header(AUTHORIZATION, marta()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void theInverseRouteFiltersWithItsOwnMinimum() throws Exception {
        String[] hubs = hotelAndPraia();
        HubFixtures.availableBike(fleet, events, hubs[1], "E_BIKE", 26);
        VehicleView enough = HubFixtures.availableBike(fleet, events, hubs[1], "E_BIKE", 27);

        mvc.perform(get("/api/hubs/{hub}/vehicles", hubs[1]).param("destino", hubs[0]).header(AUTHORIZATION, marta()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].code", contains(enough.code())));
    }

    @Test
    void withoutASessionTheDestinationSearchIsRefused() throws Exception {
        String[] hubs = hotelAndPraia();

        mvc.perform(get("/api/hubs/{hub}/vehicles", hubs[0]).param("destino", hubs[1]))
                .andExpect(status().isUnauthorized());
    }
}
