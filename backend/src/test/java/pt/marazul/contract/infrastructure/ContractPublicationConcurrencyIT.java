package pt.marazul.contract.infrastructure;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import pt.marazul.contract.application.ContractVersionRepository;
import pt.marazul.contract.domain.ContractVersion;
import pt.marazul.support.TestcontainersConfiguration;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, ContractPublicationConcurrencyIT.BothPublishersReadFirst.class})
class ContractPublicationConcurrencyIT {
    private static final String PUBLISHER = "publicacao-contrato-";
    private static final Instant NOW = Instant.parse("2026-12-01T09:00:00Z");
    private static final String BODY = "{\"effectiveFrom\":\"%s\",\"unlockFeeCents\":100,\"perMinuteCents\":%d,"
            + "\"depositCents\":2500,\"surchargePerMinuteCents\":10,\"surchargeToleranceMinutes\":5,"
            + "\"surchargeCapCents\":2500,\"slaCriticalHours\":4,\"slaNormalHours\":24,\"slaPlannedHours\":72,"
            + "\"minimumBatteryPercentage\":25,\"pickupWindowMinutes\":15,\"maxDurationMinutes\":240,\"minimumAge\":16,\"adultAge\":18,"
            + "\"consumptionHundredthsPerKm\":150,\"consumptionHundredthsPerClimbMeter\":6,\"autonomyMarginTenthsPp\":150,\"returnDeadline\":\"18:00\",\"roundTripSpeedKmh\":15}";

    @TestConfiguration(proxyBeanMethods = false)
    static class BothPublishersReadFirst {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(NOW, ZoneOffset.UTC);
        }

        @Bean
        @Primary
        ContractVersionRepository readTogetherRepository(JdbcContractVersionRepository repository) {
            return new ReadTogetherRepository(repository);
        }
    }

    static final class ReadTogetherRepository implements ContractVersionRepository {
        private final ContractVersionRepository delegate;
        private final CountDownLatch bothRead = new CountDownLatch(2);

        ReadTogetherRepository(ContractVersionRepository delegate) {
            this.delegate = delegate;
        }

        @Override
        public List<ContractVersion> findAll() {
            List<ContractVersion> versions = delegate.findAll();
            if (Thread.currentThread().getName().startsWith(PUBLISHER)) {
                bothRead.countDown();
                awaitTheOtherPublisher();
            }
            return versions;
        }

        @Override
        public Optional<ContractVersion> findInForceAt(Instant instant) {
            return delegate.findInForceAt(instant);
        }

        @Override
        public void save(ContractVersion version) {
            delegate.save(version);
        }

        private void awaitTheOtherPublisher() {
            try {
                if (!bothRead.await(10, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("A outra publicação não leu o histórico a tempo.");
                }
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(exception);
            }
        }
    }

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void twoSimultaneousPublicationsGiveOne201AndOne409AndConsecutiveVersions() throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        List<MvcResult> results;
        try (ExecutorService publishers = Executors.newFixedThreadPool(2, Thread.ofPlatform().name(PUBLISHER, 1).factory())) {
            Future<MvcResult> first = publishers.submit(() -> publish(start, "2026-12-02T00:00:00Z", 7));
            Future<MvcResult> second = publishers.submit(() -> publish(start, "2026-12-03T00:00:00Z", 9));
            start.countDown();
            results = List.of(first.get(30, TimeUnit.SECONDS), second.get(30, TimeUnit.SECONDS));
        }

        assertThat(results).extracting(result -> result.getResponse().getStatus()).containsExactlyInAnyOrder(201, 409);
        MvcResult created = results.stream().filter(result -> result.getResponse().getStatus() == 201).findFirst().orElseThrow();
        MvcResult conflict = results.stream().filter(result -> result.getResponse().getStatus() == 409).findFirst().orElseThrow();
        assertThat((Integer) JsonPath.read(created.getResponse().getContentAsString(), "$.version")).isEqualTo(2);
        assertThat(conflict.getResponse().getContentType()).startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        assertThat((String) JsonPath.read(conflict.getResponse().getContentAsString(), "$.rule")).isEqualTo("BR10");
        assertThat(jdbc.queryForList("SELECT version FROM contract_version ORDER BY version", Integer.class))
                .containsExactly(1, 2);
    }

    private MvcResult publish(CountDownLatch start, String effectiveFrom, int perMinuteCents) throws Exception {
        start.await();
        return mvc.perform(put("/api/contract").with(csrf()).with(user("sofia").roles("ADMINISTRATOR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY.formatted(effectiveFrom, perMinuteCents)))
                .andReturn();
    }
}
