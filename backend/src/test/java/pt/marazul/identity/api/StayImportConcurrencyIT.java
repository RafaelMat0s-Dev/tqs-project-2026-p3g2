package pt.marazul.identity.api;

import io.restassured.RestAssured;
import io.restassured.response.Response;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import pt.marazul.identity.application.StaffAccountService;
import pt.marazul.identity.domain.StaffRole;
import pt.marazul.support.TestcontainersConfiguration;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static pt.marazul.identity.api.StaysTestSupport.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({TestcontainersConfiguration.class, FixedClockConfiguration.class})
class StayImportConcurrencyIT {
    private static final int REQUESTS = 6;

    @LocalServerPort
    int port;

    @Autowired
    StaffAccountService accounts;

    @Autowired
    JdbcTemplate jdbc;

    StaffSession admin;

    @BeforeEach
    void setUp() {
        RestAssured.port = port;
        admin = StaffSession.login(accounts, StaffRole.ADMINISTRATOR);
    }

    @Test
    void concurrentImportsOfTheSameNewStayNeverFailWithAServerError() throws Exception {
        String ref = uniqueRef();
        String payload = body(stay(ref, checkIn(), checkOut(), occupant("marta", yearsAgo(30, 0), false)));
        CountDownLatch ready = new CountDownLatch(REQUESTS);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(REQUESTS);
        List<Future<Integer>> results = new ArrayList<>();
        try {
            for (int i = 0; i < REQUESTS; i++) {
                results.add(pool.submit(() -> {
                    ready.countDown();
                    start.await();
                    Response response = admin.post(payload);
                    return response.statusCode();
                }));
            }
            ready.await();
            start.countDown();
            List<Integer> statuses = new ArrayList<>();
            for (Future<Integer> result : results) {
                statuses.add(result.get());
            }

            assertThat(statuses).allMatch(status -> status == 200 || status == 409);
            assertThat(statuses).contains(200);
        } finally {
            pool.shutdownNow();
        }
        assertThat(jdbc.queryForObject("select count(*) from identity_stay where external_ref = ?", Integer.class, ref))
                .isEqualTo(1);
    }
}
