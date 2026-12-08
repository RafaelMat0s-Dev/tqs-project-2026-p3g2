package pt.marazul.autonomy;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import pt.marazul.identity.api.IdentityController;
import pt.marazul.identity.application.GuestSession;
import pt.marazul.identity.application.StaffAccountService;
import pt.marazul.identity.application.TokenIssuer;
import pt.marazul.identity.domain.StaffRole;
import pt.marazul.network.application.SegmentService;
import pt.marazul.network.domain.Segment;
import pt.marazul.support.HubFixtures;
import pt.marazul.support.TestcontainersConfiguration;

import java.time.Clock;
import java.time.Duration;
import java.util.UUID;

import static org.hamcrest.Matchers.nullValue;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class RouteIT {
    private static final String PASSWORD = "uma-palavra-passe-segura";

    @Autowired MockMvc mvc;
    @Autowired SegmentService segments;
    @Autowired TokenIssuer tokens;
    @Autowired StaffAccountService accounts;
    @Autowired Clock clock;

    private String marta() {
        GuestSession session = new GuestSession(UUID.randomUUID(), "Marta", clock.instant().plus(Duration.ofHours(1)));
        return "Bearer " + tokens.issue(session);
    }

    private Cookie coordinator() throws Exception {
        String email = "percurso-" + System.nanoTime() + "@marazul.test";
        accounts.create(email, "Duarte Coordenador", PASSWORD, StaffRole.COORDINATOR);
        return mvc.perform(post("/api/auth/login").with(csrf()).contentType("application/json")
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getCookie(IdentityController.AUTH_COOKIE);
    }

    /** Hotel -> Praia: 7 km e 60 m de subida = 14,1 pp com o contrato v1 (150 e 6 centésimas). */
    private String[] hotelAndPraia() {
        String hotel = HubFixtures.uniqueHub("Hotel Alvina Mar");
        String praia = HubFixtures.uniqueHub("Praia da Ribeira");
        segments.register(new Segment(hotel, praia, 7000, 60, 0));
        return new String[] {hotel, praia};
    }

    @Test
    void aSegmentGives14Point1ppAndAMinimumOf30PercentWithTheBaseContractMargin() throws Exception {
        String[] hubs = hotelAndPraia();

        mvc.perform(get("/api/hubs/{hub}/percurso", hubs[0]).param("destino", hubs[1]).header(AUTHORIZATION, marta()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.origin").value(hubs[0]))
                .andExpect(jsonPath("$.destination").value(hubs[1]))
                .andExpect(jsonPath("$.known").value(true))
                .andExpect(jsonPath("$.consumptionPp").value(14.1))
                .andExpect(jsonPath("$.requiredBatteryPercentage").value(30));
    }

    @Test
    void theReverseDirectionUsesTheSameSegment() throws Exception {
        String[] hubs = hotelAndPraia();

        mvc.perform(get("/api/hubs/{hub}/percurso", hubs[1]).param("destino", hubs[0]).header(AUTHORIZATION, marta()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.known").value(true));
    }

    @Test
    void aDestinationWithoutASegmentIsKnownFalseWithNullFigures() throws Exception {
        String hotel = HubFixtures.uniqueHub("Hotel Alvina Mar");

        mvc.perform(get("/api/hubs/{hub}/percurso", hotel).param("destino", HubFixtures.uniqueHub("São Brás"))
                        .header(AUTHORIZATION, marta()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.known").value(false))
                .andExpect(jsonPath("$.consumptionPp").value(nullValue()))
                .andExpect(jsonPath("$.requiredBatteryPercentage").value(nullValue()));
    }

    @Test
    void aMissingOrEmptyDestinationIsKnownFalse() throws Exception {
        String hotel = HubFixtures.uniqueHub("Hotel Alvina Mar");

        mvc.perform(get("/api/hubs/{hub}/percurso", hotel).header(AUTHORIZATION, marta()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.known").value(false));
        mvc.perform(get("/api/hubs/{hub}/percurso", hotel).param("destino", "").header(AUTHORIZATION, marta()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.known").value(false));
    }

    @Test
    void withoutASessionTheRouteIsRefused() throws Exception {
        String[] hubs = hotelAndPraia();

        mvc.perform(get("/api/hubs/{hub}/percurso", hubs[0]).param("destino", hubs[1]))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void aStaffSessionCanAskForTheRoute() throws Exception {
        String[] hubs = hotelAndPraia();

        mvc.perform(get("/api/hubs/{hub}/percurso", hubs[0]).param("destino", hubs[1]).cookie(coordinator()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.known").value(true));
    }
}
