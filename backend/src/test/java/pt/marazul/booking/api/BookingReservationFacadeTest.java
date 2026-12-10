package pt.marazul.booking.api;

import org.junit.jupiter.api.BeforeEach;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import pt.marazul.booking.application.DepositPort;
import pt.marazul.booking.application.ReservationActivationService;
import pt.marazul.booking.application.ReservationNotFound;
import pt.marazul.booking.application.ReservationService;
import pt.marazul.booking.domain.Reservation;
import pt.marazul.booking.domain.ReservationLifecycleConflict;
import pt.marazul.booking.domain.Vehicle;
import pt.marazul.booking.infrastructure.InMemoryReservationRepository;
import pt.marazul.booking.infrastructure.InMemoryVehicleRepository;
import pt.marazul.support.NoOpBookingMetrics;
import pt.marazul.support.ReservationFixtures;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BookingReservationFacadeTest {
    private static final Instant NOW = Instant.parse("2026-11-20T09:00:00Z");

    private final InMemoryVehicleRepository vehicles = new InMemoryVehicleRepository();
    private final DepositPort deposit = mock(DepositPort.class);
    private final InMemoryReservationRepository reservations = new InMemoryReservationRepository();
    private final ReservationService service = new ReservationService(vehicles, reservations,
            deposit, (g, at) -> { },
            () -> new pt.marazul.booking.application.BookingTermsPort.BookingTerms(25, java.time.Duration.ofMinutes(15), java.time.Duration.ofMinutes(240), 2500, 3),
            new ReservationActivationService(reservations, vehicles, new NoOpBookingMetrics()),
            new NoOpBookingMetrics(), Clock.fixed(NOW, ZoneOffset.UTC));
    private final ReservationFacade facade = new BookingReservationFacade(service);
    private final Instant start = NOW;
    private UUID vehicleId;
    private UUID reservationId;

    @BeforeEach
    void setUp() {
        when(deposit.preAuthorize(any(), anyLong(), any())).thenReturn("sim_1");
        vehicleId = UUID.randomUUID();
        vehicles.save(new Vehicle(vehicleId, "B-17", "hotel-alvina-mar", "E_BIKE", 80, Vehicle.Status.AVAILABLE));
        reservationId = service.reserveNow(vehicleId, "marta", "tok_visa").id();
    }

    @Test
    void aCancelledReservationIsInvisibleToTheOtherModules() {
        ReservationFixtures.stored(reservations, reservations.findById(reservationId).orElseThrow().withStatus(Reservation.Status.CANCELLED));

        assertThat(facade.find(reservationId)).isEmpty();
        assertThat(facade.findReservedStartedBefore(start.plusSeconds(1))).isEmpty();
    }

    @Test
    void findsANewReservationAsReserved() {
        assertThat(facade.find(reservationId)).hasValueSatisfying(view -> {
            assertThat(view.guestId()).isEqualTo("marta");
            assertThat(view.vehicleId()).isEqualTo(vehicleId);
            assertThat(view.startsAt()).isEqualTo(start);
            assertThat(view.state()).isEqualTo(ReservationView.State.RESERVED);
        });
    }

    @Test
    void theReservationKeepsTheContractVersionInForceWhenItWasCreated() {
        assertThat(facade.find(reservationId)).map(ReservationView::contractVersion).hasValue(3);
    }

    @Test
    void unknownReservationIsEmpty() {
        assertThat(facade.find(UUID.randomUUID())).isEmpty();
    }

    @Test
    void unlockingConvertsTheReservationAndPutsTheVehicleInUse() {
        facade.markUnlocked(reservationId);

        assertThat(facade.find(reservationId)).map(ReservationView::state).hasValue(ReservationView.State.CONVERTED);
        assertThat(vehicles.findById(vehicleId)).map(Vehicle::status).hasValue(Vehicle.Status.IN_USE);
    }

    @Test
    void expiringFreesTheVehicle() {
        facade.expire(reservationId);

        assertThat(facade.find(reservationId)).map(ReservationView::state).hasValue(ReservationView.State.EXPIRED);
        assertThat(vehicles.findById(vehicleId)).map(Vehicle::status).hasValue(Vehicle.Status.AVAILABLE);
    }

    @Test
    void anExpiredReservationNoLongerBlocksTheGuestOrTheVehicle() {
        facade.expire(reservationId);

        assertThat(service.reserveNow(vehicleId, "marta", "tok_visa").id()).isNotEqualTo(reservationId);
    }

    @Test
    void onlyReservedReservationsThatAlreadyStartedAreDueForExpiry() {
        assertThat(facade.findReservedStartedBefore(start)).isEmpty();
        assertThat(facade.findReservedStartedBefore(start.plusSeconds(1))).extracting(ReservationView::id).containsExactly(reservationId);

        facade.markUnlocked(reservationId);
        assertThat(facade.findReservedStartedBefore(start.plusSeconds(1))).isEmpty();
    }

    @Test
    void reservingPutsTheVehicleInReserved() {
        assertThat(vehicles.findById(vehicleId)).map(Vehicle::status).hasValue(Vehicle.Status.RESERVED);
    }

    @Test
    void expiringReleasesTheDepositAuthorizationExactlyOnce() {
        facade.expire(reservationId);

        verify(deposit, times(1)).release("sim_1");
    }

    @Test
    void expiringTwiceFailsTheSecondTimeAndDoesNotReleaseTheDepositAgain() {
        facade.expire(reservationId);

        assertThatThrownBy(() -> facade.expire(reservationId)).isInstanceOf(IllegalStateException.class);
        verify(deposit, times(1)).release("sim_1");
    }

    @Test
    void unlockingConvertsWithoutReleasingTheDeposit() {
        facade.markUnlocked(reservationId);

        verify(deposit, never()).release(any());
    }

    enum Action { UNLOCK, EXPIRE }

    @ParameterizedTest(name = "de {0}, {1} é permitido: {2}")
    @CsvSource({
            "RESERVED, UNLOCK, true",
            "RESERVED, EXPIRE, true",
            "CONVERTED, UNLOCK, false",
            "CONVERTED, EXPIRE, false",
            "EXPIRED, UNLOCK, false",
            "EXPIRED, EXPIRE, false"
    })
    void onlyAReservedReservationCanBeUnlockedOrExpired(ReservationView.State from, Action action, boolean allowed) {
        switch (from) {
            case CONVERTED -> facade.markUnlocked(reservationId);
            case EXPIRED -> facade.expire(reservationId);
            case RESERVED -> { }
        }
        ThrowingCallable transition = action == Action.UNLOCK
                ? () -> facade.markUnlocked(reservationId)
                : () -> facade.expire(reservationId);

        if (allowed) {
            assertThatCode(transition).doesNotThrowAnyException();
        } else {
            assertThatThrownBy(transition).isInstanceOf(action == Action.UNLOCK
                    ? pt.marazul.shared.domain.BusinessRuleConflict.class : IllegalStateException.class);
        }
    }

    @Test
    void aReturnedTripCompletesTheReservationAndShowsItsContractVersion() {
        facade.markUnlocked(reservationId);

        facade.complete(reservationId);
        facade.complete(reservationId);

        assertThat(facade.find(reservationId)).hasValueSatisfying(view -> {
            assertThat(view.state()).isEqualTo(ReservationView.State.COMPLETED);
            assertThat(view.contractVersion()).isEqualTo(1);
        });
        assertThat(service.mine("marta")).isEmpty();
        verify(deposit, never()).release(any());
    }

    @Test
    void aReservationThatWasNotUnlockedCannotBeCompleted() {
        assertThatThrownBy(() -> facade.complete(reservationId)).isInstanceOf(ReservationLifecycleConflict.class);
        assertThatThrownBy(() -> facade.complete(UUID.randomUUID())).isInstanceOf(ReservationNotFound.class);
    }
}
