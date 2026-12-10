package pt.marazul.trip.infrastructure;

import org.junit.jupiter.api.Test;
import pt.marazul.booking.api.ReservationFacade;
import pt.marazul.booking.api.ReservationView;
import pt.marazul.trip.application.ReservationSnapshot;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class BookingReservationAdapterTest {
    private static final Instant STARTS_AT = Instant.parse("2026-07-15T16:00:00Z");

    private final ReservationView view = new ReservationView(UUID.randomUUID(), UUID.randomUUID(), "marta",
            STARTS_AT, ReservationView.State.RESERVED, 3, 2500, "auth-1");
    private final BookingReservationAdapter adapter = new BookingReservationAdapter(new SingleReservation(view));

    @Test
    void theSnapshotKeepsTheContractVersionOfTheReservation() {
        assertThat(adapter.find(view.id()).map(ReservationSnapshot::contractVersion)).hasValue(3);
    }

    @Test
    void theReservationsToExpireKeepTheContractVersion() {
        assertThat(adapter.findReservedStartedBefore(STARTS_AT.plusSeconds(60)))
                .extracting(ReservationSnapshot::contractVersion)
                .containsExactly(3);
    }

    @Test
    void theSnapshotCopiesTheOtherFields() {
        ReservationSnapshot snapshot = adapter.find(view.id()).orElseThrow();

        assertThat(snapshot.vehicleId()).isEqualTo(view.vehicleId());
        assertThat(snapshot.guestId()).isEqualTo("marta");
        assertThat(snapshot.startsAt()).isEqualTo(STARTS_AT);
        assertThat(snapshot.state()).isEqualTo(ReservationSnapshot.State.RESERVED);
        assertThat(snapshot.depositCents()).isEqualTo(2500);
        assertThat(snapshot.paymentAuthorizationId()).isEqualTo("auth-1");
    }

    private record SingleReservation(ReservationView view) implements ReservationFacade {
        @Override
        public Optional<ReservationView> find(UUID reservationId) {
            return view.id().equals(reservationId) ? Optional.of(view) : Optional.empty();
        }

        @Override
        public List<ReservationView> findReservedStartedBefore(Instant instant) {
            return view.startsAt().isBefore(instant) ? List.of(view) : List.of();
        }

        @Override
        public void markUnlocked(UUID reservationId) {
            // não é usado nestes testes
        }

        @Override
        public void expire(UUID reservationId) {
            // não é usado nestes testes
        }

        @Override
        public void complete(UUID reservationId) {
            // não é usado nestes testes
        }
    }
}
