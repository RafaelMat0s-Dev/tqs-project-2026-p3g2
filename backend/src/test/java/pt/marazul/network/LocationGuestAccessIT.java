package pt.marazul.network;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import pt.marazul.identity.application.GuestSession;
import pt.marazul.identity.application.TokenIssuer;
import pt.marazul.network.application.LocationService;
import pt.marazul.network.domain.Location;
import pt.marazul.support.TestcontainersConfiguration;

import java.time.Clock;
import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class LocationGuestAccessIT {
    @Autowired MockMvc mvc;
    @Autowired LocationService locations;
    @Autowired TokenIssuer tokens;
    @Autowired Clock clock;

    private final String hotel = "hotel-alvina-mar-" + UUID.randomUUID().toString().substring(0, 8);

    private String guest(Duration validFor) {
        GuestSession session = new GuestSession(UUID.randomUUID(), "Marta", clock.instant().plus(validFor));
        return "Bearer " + tokens.issue(session);
    }

    @Test
    void aGuestSeesTheNetwork() throws Exception {
        locations.register(Location.hub(hotel, "Hotel Alvina Mar", 32.65, -16.91, 12));

        mvc.perform(get("/api/locations").header(AUTHORIZATION, guest(Duration.ofHours(1))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].code", hasItem(hotel)));
    }

    @Test
    void withoutASessionTheNetworkIsRefused() throws Exception {
        mvc.perform(get("/api/locations")).andExpect(status().isUnauthorized());
    }

    @Test
    void anExpiredGuestSessionIsRefused() throws Exception {
        mvc.perform(get("/api/locations").header(AUTHORIZATION, guest(Duration.ofSeconds(-1))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void aGuestCannotCreateHubs() throws Exception {
        mvc.perform(post("/api/hubs").header(AUTHORIZATION, guest(Duration.ofHours(1)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"" + hotel + "\",\"name\":\"Hotel Alvina Mar\",\"latitude\":32.65,"
                                + "\"longitude\":-16.91,\"docks\":12}"))
                .andExpect(status().is4xxClientError());

        assertThat(locations.find(hotel)).isEmpty();
    }
}
