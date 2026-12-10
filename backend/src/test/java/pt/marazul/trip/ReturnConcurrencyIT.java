package pt.marazul.trip;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import pt.marazul.booking.application.ReservationRepository;
import pt.marazul.booking.application.VehicleRepository;
import pt.marazul.fleet.api.FleetApi;
import pt.marazul.fleet.api.VehicleView;
import pt.marazul.network.application.LocationService;
import pt.marazul.shared.infrastructure.ClockConfiguration;
import pt.marazul.support.HubFixtures;
import pt.marazul.support.ReservationFixtures;
import pt.marazul.support.ReturnNetwork;
import pt.marazul.support.TestcontainersConfiguration;
import pt.marazul.trip.application.ReturnRefused;
import pt.marazul.trip.application.ReturnService;
import pt.marazul.trip.application.UnlockService;
import pt.marazul.trip.domain.TripReturn;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

@SpringBootTest(properties = "marazul.trip.expiry-interval=1h")
@Import({TestcontainersConfiguration.class, ReturnConcurrencyIT.FixedTime.class})
class ReturnConcurrencyIT {
    private static final Instant NOW = Instant.parse("2026-12-07T10:30:00Z");

    @TestConfiguration(proxyBeanMethods = false)
    static class FixedTime {
        @Bean
        @Primary
        Clock returnConcurrencyClock() {
            return Clock.fixed(NOW, ClockConfiguration.OPERATING_ZONE);
        }
    }

    private record OnTrip(String guestId, UUID tripId, UUID vehicleId) { }

    @Autowired
    ReturnService returns;

    @Autowired
    UnlockService unlock;

    @Autowired
    ReservationRepository reservations;

    @Autowired
    VehicleRepository vehicles;

    @Autowired
    LocationService locations;

    @Autowired
    FleetApi fleet;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    PlatformTransactionManager transactions;

    private ReturnNetwork network;

    @BeforeEach
    void setUp() {
        network = new ReturnNetwork(locations, fleet);
    }

    private OnTrip onTrip(String name) {
        String origin = network.hubNorthOf("Hub de partida", 20, 0, 5000);
        VehicleView bike = HubFixtures.registerActive(fleet, origin, "E_BIKE");
        String guestId = name.toLowerCase() + "-" + UUID.randomUUID();
        UUID reservation = ReservationFixtures.reserved(reservations, vehicles, bike.id(), guestId,
                NOW.minus(Duration.ofMinutes(1)));
        UUID tripId = unlock.unlock(reservation, guestId, null).id();
        return new OnTrip(guestId, tripId, bike.id());
    }

    private int waitingLocks() {
        Integer waiting = jdbc.queryForObject("SELECT count(*) FROM pg_locks WHERE NOT granted", Integer.class);
        return waiting == null ? 0 : waiting;
    }

    @Test
    void aReturnWaitsForTheHubLockAndCountsTheDockTakenMeanwhile() throws Exception {
        String hotel = network.hub("Hotel Alvina Mar", 4, 3);
        OnTrip marta = onTrip("Marta");
        OnTrip pedro = onTrip("Pedro");
        ExecutorService pool = Executors.newSingleThreadExecutor();
        try {
            Future<TripReturn> waiting = new TransactionTemplate(transactions).execute(status -> {
                jdbc.queryForList("SELECT code FROM network_location WHERE code = ? FOR UPDATE", hotel);
                Future<TripReturn> submitted = pool.submit(() -> returns.returnTrip(marta.tripId(), marta.guestId(), hotel));
                await().atMost(Duration.ofSeconds(10)).until(() -> waitingLocks() > 0);
                jdbc.update("UPDATE fleet_vehicle SET status = 'AVAILABLE', base_hub_code = ? WHERE id = ?", hotel,
                        pedro.vehicleId());
                return submitted;
            });
            assertThatThrownBy(() -> waiting.get(10, TimeUnit.SECONDS))
                    .hasCauseInstanceOf(ReturnRefused.class);
        } finally {
            pool.shutdownNow();
        }
        assertThat(fleet.findById(marta.vehicleId()).orElseThrow().status()).isEqualTo(VehicleView.Status.IN_USE);
    }

    @RepeatedTest(5)
    void twoReturnsAtTheSameTimeOnTheLastFreeDockAcceptOneAndRefuseTheOtherWithBr12() throws Exception {
        String hotel = network.hub("Hotel Alvina Mar", 4, 3);
        List<OnTrip> guests = List.of(onTrip("Marta"), onTrip("Pedro"));
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<TripReturn>> results = new ArrayList<>();
        try {
            for (OnTrip guest : guests) {
                results.add(pool.submit(() -> {
                    ready.countDown();
                    go.await();
                    return returns.returnTrip(guest.tripId(), guest.guestId(), hotel);
                }));
            }
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            go.countDown();
            int accepted = 0;
            int refused = 0;
            for (Future<TripReturn> result : results) {
                try {
                    result.get(30, TimeUnit.SECONDS);
                    accepted++;
                } catch (ExecutionException failure) {
                    assertThat(failure.getCause()).isInstanceOfSatisfying(ReturnRefused.class,
                            refusal -> assertThat(refusal.rule()).isEqualTo("BR12"));
                    refused++;
                }
            }
            assertThat(accepted).isEqualTo(1);
            assertThat(refused).isEqualTo(1);
        } finally {
            pool.shutdownNow();
        }
        assertThat(jdbc.queryForObject("SELECT count(*) FROM fleet_vehicle WHERE base_hub_code = ? AND status = 'AVAILABLE'",
                Integer.class, hotel)).isEqualTo(4);
    }
}
