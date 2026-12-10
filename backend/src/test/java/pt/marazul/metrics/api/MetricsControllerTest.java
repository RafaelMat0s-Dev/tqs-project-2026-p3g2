package pt.marazul.metrics.api;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import pt.marazul.identity.application.GuestLoginService;
import pt.marazul.identity.application.JwtService;
import pt.marazul.identity.application.StaffAccountService;
import pt.marazul.identity.infrastructure.SecurityConfiguration;
import pt.marazul.metrics.application.BusinessMetricsService;
import pt.marazul.metrics.application.TechnicalMetricsService;
import pt.marazul.metrics.domain.TechnicalSummary;

import java.util.OptionalLong;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(MetricsController.class)
@Import({SecurityConfiguration.class, JwtService.class})
class MetricsControllerTest {
    private static final String URL = "/api/metrics/technical";

    @Autowired
    MockMvc mvc;

    @MockitoBean
    TechnicalMetricsService metrics;

    @MockitoBean
    BusinessMetricsService businessMetrics;

    @MockitoBean
    StaffAccountService staffAccounts;

    @MockitoBean
    GuestLoginService guestLogin;

    private void summary(long requests, Long latency, Long tenths, Long delayMillis, boolean errors, boolean delay) {
        when(metrics.current()).thenReturn(new TechnicalSummary(requests, opt(latency), opt(tenths), opt(delayMillis),
                errors, delay));
    }

    private static OptionalLong opt(Long value) {
        return value == null ? OptionalLong.empty() : OptionalLong.of(value);
    }

    private String json() throws Exception {
        return mvc.perform(get(URL)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMINISTRATOR", "COORDINATOR", "CLIENT_MANAGER"})
    void managersAndOperatorsAndAdministratorsSeeTheMetrics(String role) throws Exception {
        summary(0, null, null, null, false, false);
        mvc.perform(get(URL).with(org.springframework.security.test.web.servlet.request
                .SecurityMockMvcRequestPostProcessors.user("x").roles(role))).andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = "TECHNICIAN")
    void technicianIsForbidden() throws Exception {
        summary(0, null, null, null, false, false);
        mvc.perform(get(URL)).andExpect(status().isForbidden());
    }

    @Test
    void anonymousIsUnauthorized() throws Exception {
        mvc.perform(get(URL)).andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(roles = "CLIENT_MANAGER")
    void withDataTheFieldsAreRenderedAsNumbers() throws Exception {
        summary(200, 300L, 5L, 2000L, false, false);
        mvc.perform(get(URL)).andExpect(status().isOk()).andExpect(content().json("""
                {"requests":200,"latencyP95Millis":300,"serverErrorPercent":0.5,"telemetryDelayP95Seconds":2,
                 "serverErrorsAboveLimit":false,"telemetryDelayAboveLimit":false}""", true));
        // exact text: neither 2.0 nor 1E+1 may slip through a lenient JSON comparison
        org.assertj.core.api.Assertions.assertThat(json())
                .contains("\"serverErrorPercent\":0.5,").contains("\"telemetryDelayP95Seconds\":2,");
    }

    @Test
    @WithMockUser(roles = "CLIENT_MANAGER")
    void delayAboveTheLimitIsFlagged() throws Exception {
        summary(10, 100L, 0L, 6000L, false, true);
        org.assertj.core.api.Assertions.assertThat(json())
                .contains("\"telemetryDelayP95Seconds\":6,").contains("\"telemetryDelayAboveLimit\":true");
    }

    @ParameterizedTest
    @CsvSource({"2500,2.5", "6000,6", "500,0.5", "10000,10", "5001,5.001"})
    @WithMockUser(roles = "CLIENT_MANAGER")
    void delayIsInSecondsWithoutUselessZerosOrExponent(long millis, String text) throws Exception {
        summary(10, 100L, 0L, millis, false, false);
        org.assertj.core.api.Assertions.assertThat(json()).contains("\"telemetryDelayP95Seconds\":" + text + ",");
    }

    @ParameterizedTest
    @CsvSource({"0,0.0", "5,0.5", "10,1.0", "11,1.1", "100,10.0", "1000,100.0"})
    @WithMockUser(roles = "CLIENT_MANAGER")
    void serverErrorPercentKeepsOneDecimal(long tenths, String text) throws Exception {
        summary(1000, 100L, tenths, 1000L, false, false);
        org.assertj.core.api.Assertions.assertThat(json()).contains("\"serverErrorPercent\":" + text + ",");
    }

    @Test
    @WithMockUser(roles = "CLIENT_MANAGER")
    void emptyWindowGivesNullsAndFalseFlags() throws Exception {
        summary(0, null, null, null, false, false);
        mvc.perform(get(URL)).andExpect(status().isOk()).andExpect(content().json("""
                {"requests":0,"latencyP95Millis":null,"serverErrorPercent":null,"telemetryDelayP95Seconds":null,
                 "serverErrorsAboveLimit":false,"telemetryDelayAboveLimit":false}""", true));
    }
}
