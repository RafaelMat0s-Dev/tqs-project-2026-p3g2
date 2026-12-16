package pt.marazul.identity.infrastructure;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import pt.marazul.support.TestcontainersConfiguration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class ActiveUsersMetricsIT {
    private static final String STAFF_SERIES = "marazul_users_active{kind=\"staff\"}";
    private static final String GUEST_SERIES = "marazul_users_active{kind=\"guest\"}";
    private static final String ACTIVE_REQUESTS_SERIES = "marazul_http_requests_inflight ";

    @Autowired
    MockMvc mvc;

    @Test
    void anAuthenticatedStaffRequestShowsUpAsAnActiveUser() throws Exception {
        mvc.perform(get("/api/contract").with(user("helena-metricas@marazul.test").roles("CLIENT_MANAGER")));

        String body = scrape();

        assertThat(value(body, STAFF_SERIES)).isGreaterThanOrEqualTo(1.0);
        assertThat(value(body, GUEST_SERIES)).isGreaterThanOrEqualTo(0.0);
    }

    @Test
    void prometheusExposesRequestsInProgress() throws Exception {
        assertThat(scrape()).contains(ACTIVE_REQUESTS_SERIES);
    }

    private String scrape() throws Exception {
        return mvc.perform(get("/actuator/prometheus")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private static double value(String body, String series) {
        String line = body.lines()
                .filter(candidate -> candidate.startsWith(series))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Série em falta: " + series));
        return Double.parseDouble(line.substring(line.lastIndexOf(' ') + 1));
    }
}
