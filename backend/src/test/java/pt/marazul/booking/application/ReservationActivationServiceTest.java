package pt.marazul.booking.application;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import pt.marazul.booking.domain.Reservation;
import pt.marazul.booking.domain.Vehicle;
import pt.marazul.booking.infrastructure.InMemoryReservationRepository;
import pt.marazul.booking.infrastructure.InMemoryVehicleRepository;
import pt.marazul.support.ReservationFixtures;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class ReservationActivationServiceTest {
    private static final Instant START = Instant.parse("2026-12-10T10:00:00Z");

    private final VehicleRepository vehicles = new InMemoryVehicleRepository();
    private final ReservationRepository reservations = new InMemoryReservationRepository();
    private final BookingMetrics metrics = mock(BookingMetrics.class);
    private final ReservationActivationService activation = new ReservationActivationService(reservations, vehicles, metrics);
    private final UUID vehicleId = UUID.randomUUID();

    private Reservation scheduledAt(Instant start, Reservation.Status status) {
        return ReservationFixtures.stored(reservations, Reservation.scheduled(UUID.randomUUID(), vehicleId, "marta", start, Duration.ofMinutes(15),
                Duration.ofMinutes(240), 2500, 1).withStatus(status));
    }

    private void vehicleIs(Vehicle.Status status) {
        vehicles.save(new Vehicle(vehicleId, "B-17", "hotel-alvina-mar", "E_BIKE", 80, status));
    }

    private Vehicle.Status vehicleStatus() {
        return vehicles.findById(vehicleId).orElseThrow().status();
    }

    @ParameterizedTest(name = "agora {0} s depois do início: ativada = {1}")
    @CsvSource({"-1, false", "0, true", "1, true"})
    void aReservationActivatesItsVehicleFromTheStartInstant(long offsetSeconds, boolean activated) {
        vehicleIs(Vehicle.Status.AVAILABLE);
        scheduledAt(START, Reservation.Status.RESERVED);

        int count = activation.activateDue(START.plusSeconds(offsetSeconds));

        assertThat(count).isEqualTo(activated ? 1 : 0);
        assertThat(vehicleStatus()).isEqualTo(activated ? Vehicle.Status.RESERVED : Vehicle.Status.AVAILABLE);
        if (activated) {
            verify(metrics).activated();
        } else {
            verify(metrics, never()).activated();
        }
    }

    @ParameterizedTest
    @EnumSource(value = Reservation.Status.class, names = "RESERVED", mode = EnumSource.Mode.EXCLUDE)
    void onlyReservedReservationsActivate(Reservation.Status status) {
        vehicleIs(Vehicle.Status.AVAILABLE);
        scheduledAt(START, status);

        assertThat(activation.activateDue(START)).isZero();
        assertThat(vehicleStatus()).isEqualTo(Vehicle.Status.AVAILABLE);
    }

    @Test
    void aVehicleAlreadyReservedIsLeftAloneWithoutWarningMetric() {
        vehicleIs(Vehicle.Status.RESERVED);
        scheduledAt(START, Reservation.Status.RESERVED);

        assertThat(activation.activateDue(START)).isZero();
        verify(metrics, never()).activationSkipped();
    }

    @ParameterizedTest
    @EnumSource(value = Vehicle.Status.class, names = {"IN_USE", "MAINTENANCE", "DISABLED", "RETIRED"})
    void anUnavailableVehicleKeepsTheReservationAndCountsASkippedActivation(Vehicle.Status status) {
        vehicleIs(status);
        Reservation reservation = scheduledAt(START, Reservation.Status.RESERVED);

        assertThat(activation.activateDue(START)).isZero();
        assertThat(vehicleStatus()).isEqualTo(status);
        assertThat(reservations.findById(reservation.id())).hasValueSatisfying(r -> assertThat(r.status()).isEqualTo(Reservation.Status.RESERVED));
        verify(metrics).activationSkipped();
    }

    @Test
    void anUnknownVehicleCountsASkippedActivation() {
        scheduledAt(START, Reservation.Status.RESERVED);

        assertThat(activation.activateDue(START)).isZero();
        verify(metrics).activationSkipped();
    }
}
