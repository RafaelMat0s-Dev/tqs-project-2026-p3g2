package pt.marazul.metrics.api;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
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
import pt.marazul.metrics.application.BusinessMetrics;
import pt.marazul.metrics.application.BusinessMetricsService;
import pt.marazul.metrics.application.TechnicalMetricsService;
import pt.marazul.metrics.domain.ReportingPeriod;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(MetricsController.class)
@Import({SecurityConfiguration.class, JwtService.class})
class BusinessMetricsControllerTest {
    private static final String URL = "/api/metrics/business";
    private static final String JANUARY = "?from=2026-01-01&to=2026-01-31";

    @Autowired
    MockMvc mvc;

    @MockitoBean
    BusinessMetricsService business;

    @MockitoBean
    TechnicalMetricsService technical;

    @MockitoBean
    StaffAccountService staffAccounts;

    @MockitoBean
    GuestLoginService guestLogin;

    private void january(long uses, String perDay, int closed, int onTime, String percent) {
        when(business.report(any())).thenReturn(new BusinessMetrics(
                new ReportingPeriod(LocalDate.parse("2026-01-01"), LocalDate.parse("2026-01-31")), uses,
                new BigDecimal(perDay), closed, onTime, Optional.ofNullable(percent).map(BigDecimal::new)));
    }

    @Test
    @WithMockUser(roles = "CLIENT_MANAGER")
    void theManagerSeesTheIndicatorsOfTheMonth() throws Exception {
        january(1271, "41.0", 19, 18, "94.7");

        String body = mvc.perform(get(URL + JANUARY)).andExpect(status().isOk()).andExpect(content().json("""
                {"from":"2026-01-01","to":"2026-01-31","days":31,"uses":1271,"usesPerDay":41.0,
                 "ticketsClosed":19,"ticketsOnTime":18,"ticketsOnTimePercent":94.7}""", true))
                .andReturn().getResponse().getContentAsString();
        // texto exato: 41.0 e não 41
        assertThat(body).contains("\"usesPerDay\":41.0").contains("\"ticketsOnTimePercent\":94.7");
    }

    @Test
    @WithMockUser(roles = "CLIENT_MANAGER")
    void theServiceReceivesTheRequestedPeriod() throws Exception {
        january(0, "0.0", 0, 0, null);
        mvc.perform(get(URL + JANUARY)).andExpect(status().isOk());

        org.mockito.Mockito.verify(business).report(
                new ReportingPeriod(LocalDate.parse("2026-01-01"), LocalDate.parse("2026-01-31")));
    }

    @Test
    @WithMockUser(roles = "CLIENT_MANAGER")
    void withoutClosedTicketsThePercentIsNull() throws Exception {
        january(1271, "41.0", 0, 0, null);

        mvc.perform(get(URL + JANUARY)).andExpect(status().isOk()).andExpect(content().json("""
                {"from":"2026-01-01","to":"2026-01-31","days":31,"uses":1271,"usesPerDay":41.0,
                 "ticketsClosed":0,"ticketsOnTime":0,"ticketsOnTimePercent":null}""", true));
    }

    @Test
    @WithMockUser(roles = "CLIENT_MANAGER")
    void theResponseHasOnlyAggregatedKeysAndNoIdentifiersOrRoutes() throws Exception {
        january(1271, "41.0", 19, 18, "94.7");

        String body = mvc.perform(get(URL + JANUARY)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        Map<String, Object> json = JsonPath.read(body, "$");
        assertThat(json.keySet()).isEqualTo(Set.of("from", "to", "days", "uses", "usesPerDay", "ticketsClosed",
                "ticketsOnTime", "ticketsOnTimePercent"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMINISTRATOR", "COORDINATOR", "CLIENT_MANAGER"})
    void managersOperatorsAndAdministratorsSeeTheIndicators(String role) throws Exception {
        january(0, "0.0", 0, 0, null);
        mvc.perform(get(URL + JANUARY).with(user("x").roles(role))).andExpect(status().isOk());
    }

    @ParameterizedTest
    @ValueSource(strings = {"TECHNICIAN", "GUEST"})
    void techniciansAndGuestsAreForbidden(String role) throws Exception {
        mvc.perform(get(URL + JANUARY).with(user("x").roles(role))).andExpect(status().isForbidden());
        verifyNoInteractions(business);
    }

    @Test
    void anonymousIsUnauthorized() throws Exception {
        mvc.perform(get(URL + JANUARY)).andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(roles = "CLIENT_MANAGER")
    void fromAfterToIsAnUnprocessablePeriod() throws Exception {
        mvc.perform(get(URL + "?from=2026-02-01&to=2026-01-31")).andExpect(status().isUnprocessableEntity())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.rule").value("PERIOD"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "?from=2026-01-01", "?to=2026-01-31", "?from=ontem&to=2026-01-31",
            "?from=2026-01-01&to=2026-13-40", "?from=01/01/2026&to=31/01/2026"})
    @WithMockUser(roles = "CLIENT_MANAGER")
    void missingOrMalformedDatesAreBadRequests(String query) throws Exception {
        mvc.perform(get(URL + query)).andExpect(status().isBadRequest());
        verifyNoInteractions(business);
    }
}
