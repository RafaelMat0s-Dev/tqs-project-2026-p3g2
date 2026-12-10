package pt.marazul.contract.api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import pt.marazul.contract.application.ContractMetrics;
import pt.marazul.contract.application.ContractService;
import pt.marazul.contract.application.ContractVersionRepository;
import pt.marazul.identity.application.GuestLoginService;
import pt.marazul.identity.application.JwtService;
import pt.marazul.identity.application.StaffAccountService;
import pt.marazul.identity.infrastructure.SecurityConfiguration;
import pt.marazul.support.InMemoryContractVersionRepository;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ContractController.class)
@Import({SecurityConfiguration.class, JwtService.class, ContractService.class, ContractControllerTest.Fixtures.class})
class ContractControllerTest {
    static final Instant NOW = Instant.parse("2026-12-01T09:00:00Z");

    @TestConfiguration(proxyBeanMethods = false)
    static class Fixtures {
        @Bean
        Clock clock() {
            return Clock.fixed(NOW, ZoneOffset.UTC);
        }

        @Bean
        ContractVersionRepository contractVersionRepository() {
            return new InMemoryContractVersionRepository();
        }
    }

    @Autowired
    MockMvc mvc;

    @MockitoBean
    ContractMetrics contractMetrics;

    @MockitoBean
    StaffAccountService staffAccounts;

    @MockitoBean
    GuestLoginService guestLogin;

    @Autowired
    InMemoryContractVersionRepository versionRepository;

    @BeforeEach
    void resetContractVersions() {
        versionRepository.reset();
    }

    private static String body(String field, int value) {
        String json = "{\"unlockFeeCents\":100,\"perMinuteCents\":7,\"depositCents\":2500,"
                + "\"surchargePerMinuteCents\":10,\"surchargeToleranceMinutes\":5,\"surchargeCapCents\":2500,"
                + "\"slaCriticalHours\":4,\"slaNormalHours\":24,\"slaPlannedHours\":72,"
                + "\"minimumBatteryPercentage\":25,\"pickupWindowMinutes\":15,\"maxDurationMinutes\":240,\"minimumAge\":16,\"adultAge\":18,"
            + "\"consumptionHundredthsPerKm\":150,\"consumptionHundredthsPerClimbMeter\":6,\"autonomyMarginTenthsPp\":150,\"returnDeadline\":\"18:00\",\"roundTripSpeedKmh\":15}";
        return field == null ? json : json.replaceAll("\"" + field + "\":-?\\d+", "\"" + field + "\":" + value);
    }

    private MockHttpServletRequestBuilder publish(String json) {
        return put("/api/contract").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json);
    }

    @Test
    @WithMockUser(roles = "COORDINATOR")
    void operatorSeesTheContractV1() throws Exception {
        mvc.perform(get("/api/contract"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(1))
                .andExpect(jsonPath("$.unlockFeeCents").value(100))
                .andExpect(jsonPath("$.perMinuteCents").value(5))
                .andExpect(jsonPath("$.depositCents").value(2500))
                .andExpect(jsonPath("$.surchargePerMinuteCents").value(10))
                .andExpect(jsonPath("$.surchargeToleranceMinutes").value(5))
                .andExpect(jsonPath("$.surchargeCapCents").value(2500))
                .andExpect(jsonPath("$.slaCriticalHours").value(4))
                .andExpect(jsonPath("$.slaNormalHours").value(24))
                .andExpect(jsonPath("$.slaPlannedHours").value(72))
                .andExpect(jsonPath("$.minimumBatteryPercentage").value(25))
                .andExpect(jsonPath("$.pickupWindowMinutes").value(15))
                .andExpect(jsonPath("$.maxDurationMinutes").value(240))
                .andExpect(jsonPath("$.minimumAge").value(16))
                .andExpect(jsonPath("$.adultAge").value(18))
                .andExpect(jsonPath("$.consumptionHundredthsPerKm").value(150))
                .andExpect(jsonPath("$.consumptionHundredthsPerClimbMeter").value(6))
                .andExpect(jsonPath("$.autonomyMarginTenthsPp").value(150))
                .andExpect(jsonPath("$.returnDeadline").value("18:00"))
                .andExpect(jsonPath("$.roundTripSpeedKmh").value(15));
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMINISTRATOR", "COORDINATOR", "CLIENT_MANAGER"})
    void staffWhoManageOperationsAndClientsCanReadTheContract(String role) throws Exception {
        mvc.perform(get("/api/contract").with(user("staff").roles(role)))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = "TECHNICIAN")
    void technicianCannotReadTheContract() throws Exception {
        mvc.perform(get("/api/contract")).andExpect(status().isForbidden());
    }

    @Test
    void readingWithoutASessionIs401() throws Exception {
        mvc.perform(get("/api/contract"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void publishingWithoutASessionIs401() throws Exception {
        mvc.perform(publish(body(null, 0)))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("urn:marazul:erro:nao-autenticado"))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.instance").value("/api/contract"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"CLIENT_MANAGER", "TECHNICIAN", "COORDINATOR"})
    void onlyTheAdministratorPublishes(String role) throws Exception {
        mvc.perform(publish(body(null, 0)).with(user("staff").roles(role)))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("urn:marazul:erro:acesso-negado"))
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.instance").value("/api/contract"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"CLIENT_MANAGER", "TECHNICIAN", "COORDINATOR"})
    void anInvalidBodyFromAForbiddenRoleIsStill403(String role) throws Exception {
        mvc.perform(publish("{}").with(user("staff").roles(role)))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    @WithMockUser(roles = "ADMINISTRATOR")
    void administratorPublishesVersion2AndVersion1IsUntouched() throws Exception {
        mvc.perform(publish(body(null, 0)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.version").value(2))
                .andExpect(jsonPath("$.perMinuteCents").value(7))
                .andExpect(jsonPath("$.minimumAge").value(16))
                .andExpect(jsonPath("$.adultAge").value(18))
                .andExpect(jsonPath("$.effectiveFrom").value("2026-12-01T09:00:00Z"));

        mvc.perform(get("/api/contract")).andExpect(jsonPath("$.version").value(2));
        mvc.perform(get("/api/contract/versions/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(1))
                .andExpect(jsonPath("$.perMinuteCents").value(5));
    }

    @Test
    @WithMockUser(roles = "CLIENT_MANAGER")
    void aVersionCanBeReadByNumber() throws Exception {
        mvc.perform(get("/api/contract/versions/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unlockFeeCents").value(100));
    }

    @Test
    @WithMockUser(roles = "CLIENT_MANAGER")
    void anUnknownVersionIs404ProblemDetails() throws Exception {
        mvc.perform(get("/api/contract/versions/9"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @ParameterizedTest(name = "{0}={1} dá 422 com a regra {2}")
    @CsvSource({
            "unlockFeeCents, -1, BR10",
            "perMinuteCents, -1, BR10",
            "depositCents, -1, BR9",
            "surchargePerMinuteCents, -1, BR11",
            "surchargeToleranceMinutes, -1, BR11",
            "surchargeCapCents, -1, BR11",
            "slaCriticalHours, 0, BR15",
            "slaNormalHours, 0, BR15",
            "slaPlannedHours, 0, BR15",
            "minimumBatteryPercentage, 101, BR1",
            "pickupWindowMinutes, 0, BR6",
            "maxDurationMinutes, 29, BR11",
            "maxDurationMinutes, 481, BR11",
            "maxDurationMinutes, 500, BR11",
            "minimumAge, -1, BR14",
            "adultAge, 15, BR14",
            "consumptionHundredthsPerKm, -1, BR2",
            "consumptionHundredthsPerClimbMeter, -1, BR2",
            "autonomyMarginTenthsPp, -1, BR3",
            "autonomyMarginTenthsPp, 1001, BR3",
            "roundTripSpeedKmh, 0, BR5",
            "roundTripSpeedKmh, 101, BR5"})
    @WithMockUser(roles = "ADMINISTRATOR")
    void invalidValuesAreProblemDetailsWithTheRule(String field, int value, String rule) throws Exception {
        mvc.perform(publish(body(field, value)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(422))
                .andExpect(jsonPath("$.rule").value(rule))
                .andExpect(jsonPath("$.instance").value("/api/contract"));
    }

    @Test
    @WithMockUser(roles = "ADMINISTRATOR")
    void aDateNotAfterTheLatestVersionIs422Br10() throws Exception {
        mvc.perform(publish(body(null, 0).replace("{", "{\"effectiveFrom\":\"1970-01-01T00:00:00Z\",")))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.rule").value("BR10"));
    }

    @Test
    @WithMockUser(roles = "ADMINISTRATOR")
    void anEffectiveDateInThePastIs422Br10() throws Exception {
        mvc.perform(publish(body(null, 0).replace("{", "{\"effectiveFrom\":\"2026-12-01T08:59:59Z\",")))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.rule").value("BR10"));
    }

    @ParameterizedTest(name = "pedido sem {0} dá 400")
    @ValueSource(strings = {"minimumAge", "adultAge", "consumptionHundredthsPerKm", "consumptionHundredthsPerClimbMeter",
            "autonomyMarginTenthsPp", "roundTripSpeedKmh"})
    @WithMockUser(roles = "ADMINISTRATOR")
    void theAgesAreRequired(String field) throws Exception {
        mvc.perform(publish(body(null, 0).replaceAll(",\"" + field + "\":\\d+", "")))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(roles = "ADMINISTRATOR")
    void theReturnDeadlineIsRequired() throws Exception {
        mvc.perform(publish(body(null, 0).replace(",\"returnDeadline\":\"18:00\"", "")))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(roles = "ADMINISTRATOR")
    void aReturnDeadlineThatIsNotAnHourIs400() throws Exception {
        mvc.perform(publish(body(null, 0).replace("\"returnDeadline\":\"18:00\"", "\"returnDeadline\":\"25:00\"")))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(roles = "ADMINISTRATOR")
    void aMissingFieldIs400() throws Exception {
        mvc.perform(publish(body(null, 0).replace("\"perMinuteCents\":7,", "")))
                .andExpect(status().isBadRequest());
    }

    @ParameterizedTest(name = "{0} altera regras de uso")
    @ValueSource(strings = {"CLIENT_MANAGER", "ADMINISTRATOR"})
    void clientManagerAndAdministratorUpdateUsageRules(String role) throws Exception {
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch("/api/contract/usage-rules")
                        .with(csrf()).with(user("helena@marazul.test").roles(role))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"maxDurationMinutes\":180,\"minimumAge\":16,\"adultAge\":18}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.version").value(2))
                .andExpect(jsonPath("$.maxDurationMinutes").value(180))
                .andExpect(jsonPath("$.perMinuteCents").value(5));

        mvc.perform(get("/api/contract/versions").with(user("helena@marazul.test").roles(role)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].version").value(2))
                .andExpect(jsonPath("$[0].author").value("helena@marazul.test"))
                .andExpect(jsonPath("$[0].changes[0].field").value("maxDurationMinutes"))
                .andExpect(jsonPath("$[0].changes[0].previousValue").value("240"))
                .andExpect(jsonPath("$[0].changes[0].newValue").value("180"))
                .andExpect(jsonPath("$[1].version").value(1))
                .andExpect(jsonPath("$[1].changes").isEmpty());
    }

    @ParameterizedTest(name = "{0} não altera regras de uso")
    @ValueSource(strings = {"COORDINATOR", "TECHNICIAN"})
    void nonManagersCannotUpdateUsageRules(String role) throws Exception {
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch("/api/contract/usage-rules")
                        .with(csrf()).with(user("staff").roles(role))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"maxDurationMinutes\":180,\"minimumAge\":16,\"adultAge\":18}"))
                .andExpect(status().isForbidden());
    }

    @ParameterizedTest(name = "duração {0} dá 422 com {1}")
    @CsvSource({"29, BR11", "481, BR11", "500, BR11"})
    @WithMockUser(username = "helena@marazul.test", roles = "CLIENT_MANAGER")
    void invalidMaxDurationInUsageRulesReturns422Br11(int duration, String rule) throws Exception {
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch("/api/contract/usage-rules")
                        .with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"maxDurationMinutes\":" + duration + ",\"minimumAge\":16,\"adultAge\":18}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.rule").value(rule));
    }

    @Test
    @WithMockUser(username = "helena@marazul.test", roles = "CLIENT_MANAGER")
    void inconsistentAgesInUsageRulesReturn422Br14() throws Exception {
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch("/api/contract/usage-rules")
                        .with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"maxDurationMinutes\":180,\"minimumAge\":18,\"adultAge\":17}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.rule").value("BR14"));
    }

    @Test
    @WithMockUser(username = "helena@marazul.test", roles = "CLIENT_MANAGER")
    void clientManagerUpdatesReturnDeadlineAndSpeedWithBr5Validation() throws Exception {
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch("/api/contract/usage-rules")
                        .with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"maxDurationMinutes\":180,\"minimumAge\":16,\"adultAge\":18,\"returnDeadline\":\"19:00\",\"roundTripSpeedKmh\":20}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.returnDeadline").value("19:00"))
                .andExpect(jsonPath("$.roundTripSpeedKmh").value(20));

        mvc.perform(get("/api/contract/versions").with(user("helena@marazul.test").roles("CLIENT_MANAGER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].changes[?(@.field == 'returnDeadline')].newValue").value("19:00"))
                .andExpect(jsonPath("$[0].changes[?(@.field == 'roundTripSpeedKmh')].newValue").value("20"));
    }

    @ParameterizedTest(name = "velocidade {0} dá 422 com BR5")
    @CsvSource({"0", "101"})
    @WithMockUser(username = "helena@marazul.test", roles = "CLIENT_MANAGER")
    void invalidRoundTripSpeedInUsageRulesReturns422Br5(int speed) throws Exception {
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch("/api/contract/usage-rules")
                        .with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"maxDurationMinutes\":240,\"minimumAge\":16,\"adultAge\":18,\"returnDeadline\":\"18:00\",\"roundTripSpeedKmh\":" + speed + "}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.rule").value("BR5"));
    }

    @Test
    @WithMockUser(roles = "TECHNICIAN")
    void technicianCannotReadVersionHistory() throws Exception {
        mvc.perform(get("/api/contract/versions")).andExpect(status().isForbidden());
    }
}
