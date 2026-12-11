package pt.marazul.trip;

import io.restassured.RestAssured;
import io.restassured.response.Response;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import pt.marazul.booking.application.ReservationRepository;
import pt.marazul.booking.domain.Reservation;
import pt.marazul.fleet.api.VehicleView;
import pt.marazul.support.TestcontainersConfiguration;
import pt.marazul.support.TripJourneys;
import pt.marazul.support.TripJourneys.GuestAccess;
import pt.marazul.trip.application.TripRepository;
import pt.marazul.trip.domain.ReturnWarning;
import pt.marazul.trip.domain.Trip;
import pt.marazul.trip.infrastructure.JpaTripRepository;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "marazul.trip.expiry-interval=1h")
@Import({TestcontainersConfiguration.class, TripJourneys.Configuration.class,
        TripJourneys.BeforeTheReturnDeadline.class, UnlockAtomicityIT.FailingOnDemand.class})
class UnlockAtomicityIT {
    static final class FailingTripRepository implements TripRepository {
        private final TripRepository delegate;
        final AtomicBoolean failNextSave = new AtomicBoolean();

        FailingTripRepository(TripRepository delegate) {
            this.delegate = delegate;
        }

        @Override
        public Trip save(Trip trip) {
            if (failNextSave.getAndSet(false)) {
                throw new IllegalStateException("base de dados indisponível");
            }
            return delegate.save(trip);
        }

        @Override
        public Optional<Trip> findById(UUID id) {
            return delegate.findById(id);
        }

        @Override
        public List<Trip> findByGuest(String guestId) {
            return delegate.findByGuest(guestId);
        }

        @Override
        public Optional<Trip> findLatestOfVehicle(String vehicleCode) {
            return delegate.findLatestOfVehicle(vehicleCode);
        }

        @Override
        public boolean recordReturnWarning(UUID tripId, ReturnWarning warning) {
            return delegate.recordReturnWarning(tripId, warning);
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class FailingOnDemand {
        @Bean
        @Primary
        FailingTripRepository failingTripRepository(JpaTripRepository real) {
            return new FailingTripRepository(real);
        }
    }

    @LocalServerPort
    int port;

    @Autowired
    TripJourneys journeys;

    @Autowired
    FailingTripRepository trips;

    @Autowired
    ReservationRepository reservations;

    private TripJourneys.Network network;

    @BeforeEach
    void registerNetwork() {
        RestAssured.port = port;
        network = journeys.registerNetwork();
    }

    private Reservation.Status statusOf(UUID reservationId) {
        return reservations.findById(reservationId).orElseThrow().status();
    }

    @Test
    void aFailureSavingTheTripKeepsTheReservationAndTheUnlockCanBeRepeated() {
        GuestAccess marta = journeys.guest("Marta");
        VehicleView bike = journeys.bikeAt(network.hub());
        UUID reservation = journeys.reservationOf(marta, bike);
        trips.failNextSave.set(true);

        Response failed = journeys.unlock(marta.token(), reservation, network.viewpoint());

        assertThat(failed.statusCode()).isEqualTo(500);
        assertThat(statusOf(reservation)).isEqualTo(Reservation.Status.RESERVED);
        Response repeated = journeys.unlock(marta.token(), reservation, network.viewpoint());
        assertThat(repeated.statusCode()).as(repeated.asPrettyString()).isEqualTo(201);
        assertThat(statusOf(reservation)).isEqualTo(Reservation.Status.CONVERTED);
    }

    @Test
    void unlockingAfterThePickupWindowStillExpiresTheReservation() {
        GuestAccess marta = journeys.guest("Marta");
        UUID reservation = journeys.reservationOf(marta, journeys.bikeAt(network.hub()), Duration.ofMinutes(16));

        Response late = journeys.unlock(marta.token(), reservation, null);

        assertThat(late.statusCode()).isEqualTo(422);
        assertThat(late.jsonPath().getString("rule")).isEqualTo("BR6");
        assertThat(statusOf(reservation)).isEqualTo(Reservation.Status.EXPIRED);
    }
}
