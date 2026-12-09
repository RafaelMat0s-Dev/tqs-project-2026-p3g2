package pt.marazul.telemetry.infrastructure;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import pt.marazul.support.TestcontainersConfiguration;
import pt.marazul.telemetry.application.AlertRepository;
import pt.marazul.telemetry.domain.Alert;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class JdbcAlertRepositoryIT {
    private static final Instant T_14_00 = Instant.parse("2026-11-20T14:00:00Z");
    private static final Instant T_14_10 = Instant.parse("2026-11-20T14:10:00Z");
    private static final Instant T_14_20 = Instant.parse("2026-11-20T14:20:00Z");

    @Autowired
    AlertRepository repository;

    @Autowired
    JdbcTemplate jdbc;

    @BeforeEach
    void cleanTable() {
        jdbc.update("delete from telemetry_alert");
    }

    private static Alert alert(String vehicle, String hub, Instant at) {
        return Alert.open(UUID.randomUUID(), vehicle, hub, at);
    }

    @Test
    void openIfNoneInsertsAndThenReturnsEmptyForTheSameVehicle() {
        var first = alert("B-17", "sao-bras", T_14_00);

        assertThat(repository.openIfNone(first)).contains(first);
        assertThat(repository.openIfNone(alert("B-17", "sao-bras", T_14_10))).isEmpty();

        assertThat(repository.findOpen()).containsExactly(first);
        assertThat(repository.findById(first.id())).contains(first);
    }

    @Test
    void twoConcurrentShocksOfTheSameVehicleOpenExactlyOneAlert() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            var start = new CountDownLatch(1);
            List<Future<Optional<Alert>>> results = List.of(
                    pool.submit(() -> { start.await(); return repository.openIfNone(alert("B-17", "sao-bras", T_14_00)); }),
                    pool.submit(() -> { start.await(); return repository.openIfNone(alert("B-17", "sao-bras", T_14_00)); }));
            start.countDown();

            await().atMost(Duration.ofSeconds(10)).until(() -> results.stream().allMatch(Future::isDone));

            long inserted = 0;
            for (var f : results) {
                if (f.get().isPresent()) {
                    inserted++;
                }
            }
            assertThat(inserted).isEqualTo(1);
            assertThat(repository.findOpen()).hasSize(1);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void findOpenListsMostRecentFirst() {
        var older = alert("B-17", "sao-bras", T_14_00);
        var newest = alert("B-18", "sao-bras", T_14_20);
        var middle = alert("B-19", "sao-bras", T_14_10);
        repository.openIfNone(older);
        repository.openIfNone(newest);
        repository.openIfNone(middle);

        assertThat(repository.findOpen()).containsExactly(newest, middle, older);
    }

    @Test
    void acknowledgeIsTrueOnceAndFalseAfterwards() {
        var alert = alert("B-17", "sao-bras", T_14_00);
        repository.openIfNone(alert);

        assertThat(repository.acknowledge(alert.id(), "Rui", T_14_10)).isTrue();
        assertThat(repository.acknowledge(alert.id(), "Marta", T_14_20)).isFalse();

        var stored = repository.findById(alert.id()).orElseThrow();
        assertThat(stored.acknowledgedBy()).isEqualTo("Rui");
        assertThat(stored.acknowledgedAt()).isEqualTo(T_14_10);
        assertThat(repository.findOpen()).isEmpty();
    }

    @Test
    void acknowledgeOfUnknownAlertIsFalse() {
        assertThat(repository.acknowledge(UUID.randomUUID(), "Rui", T_14_10)).isFalse();
    }

    @Test
    void afterAcknowledgementOpenIfNoneInsertsAgain() {
        var first = alert("B-17", "sao-bras", T_14_00);
        repository.openIfNone(first);
        repository.acknowledge(first.id(), "Rui", T_14_10);
        var second = alert("B-17", "sao-bras", T_14_20);

        assertThat(repository.openIfNone(second)).contains(second);

        assertThat(repository.findOpen()).containsExactly(second);
    }

    @Test
    void alertWithoutHubIsStoredAndRead() {
        var noHub = alert("B-17", null, T_14_00);

        repository.openIfNone(noHub);

        assertThat(repository.findById(noHub.id()).orElseThrow().hubId()).isNull();
    }
}
