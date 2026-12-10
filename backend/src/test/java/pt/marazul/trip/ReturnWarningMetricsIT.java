package pt.marazul.trip;

import io.micrometer.core.instrument.MeterRegistry;
import io.restassured.RestAssured;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import pt.marazul.fleet.api.VehicleView;
import pt.marazul.support.TestcontainersConfiguration;
import pt.marazul.support.TripJourneys;
import pt.marazul.support.TripJourneys.GuestAccess;
import pt.marazul.telemetry.api.TelemetryReadingReceived;

import java.time.Clock;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "marazul.trip.expiry-interval=1h")
@Import({TestcontainersConfiguration.class, TripJourneys.Configuration.class,
        TripJourneys.BeforeTheReturnDeadline.class})
class ReturnWarningMetricsIT {
    @LocalServerPort
    int port;

    @Autowired
    MeterRegistry registry;

    @Autowired
    ApplicationEventPublisher events;

    @Autowired
    Clock clock;

    @Autowired
    TripJourneys journeys;

    @BeforeEach
    void configurePort() {
        RestAssured.port = port;
    }

    @Test
    void prometheusExposesTheWarningCounterAndTheLatencyHistogramWithoutLabels() {
        given().get("/actuator/prometheus").then().statusCode(200)
                .body(containsString("marazul_trips_return_warnings_total "))
                .body(containsString("marazul_trips_return_warning_latency_seconds_bucket{le=\"5.0\"}"))
                .body(containsString("marazul_trips_return_warning_latency_seconds_count "));
    }

    @Test
    void anIssuedWarningIncrementsTheCounterOnceAndRecordsTheLatency() {
        var network = journeys.registerNetwork();
        GuestAccess marta = journeys.guest("Marta");
        VehicleView bike = journeys.bikeAt(network.hub());
        journeys.unlock(marta.token(), journeys.reservationOf(marta, bike), network.viewpoint());
        double warningsBefore = registry.get("marazul.trips.return.warnings").counter().count();
        long latenciesBefore = registry.get("marazul.trips.return.warning.latency").timer().count();

        events.publishEvent(new TelemetryReadingReceived(bike.code(), clock.instant(), 24, false, null, false));
        events.publishEvent(new TelemetryReadingReceived(bike.code(), clock.instant(), 18, false, null, false));

        assertThat(registry.get("marazul.trips.return.warnings").counter().count()).isEqualTo(warningsBefore + 1);
        assertThat(registry.get("marazul.trips.return.warning.latency").timer().count()).isEqualTo(latenciesBefore + 1);
    }

    @Test
    void twoSimultaneousReadingsBelowTheThresholdIncrementTheCounterOnce() throws Exception {
        var network = journeys.registerNetwork();
        GuestAccess marta = journeys.guest("Marta");
        VehicleView bike = journeys.bikeAt(network.hub());
        journeys.unlock(marta.token(), journeys.reservationOf(marta, bike), network.viewpoint());
        double warningsBefore = registry.get("marazul.trips.return.warnings").counter().count();
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);

        List<Future<?>> readings = List.of(
                pool.submit(() -> publishAfter(start, bike, 24)),
                pool.submit(() -> publishAfter(start, bike, 23)));
        start.countDown();
        for (Future<?> reading : readings) {
            reading.get(10, TimeUnit.SECONDS);
        }
        pool.shutdown();

        assertThat(registry.get("marazul.trips.return.warnings").counter().count()).isEqualTo(warningsBefore + 1);
    }

    private void publishAfter(CountDownLatch start, VehicleView bike, int battery) {
        try {
            start.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
        events.publishEvent(new TelemetryReadingReceived(bike.code(), clock.instant(), battery, false, null, false));
    }
}
