package pt.marazul.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import pt.marazul.booking.application.ReservationService;
import pt.marazul.fleet.api.FleetApi;
import pt.marazul.fleet.api.VehicleView;
import pt.marazul.identity.application.CodeHasher;
import pt.marazul.identity.application.GuestDirectory;
import pt.marazul.identity.domain.Guest;
import pt.marazul.identity.domain.Stay;
import pt.marazul.shared.domain.BusinessRuleViolation;
import pt.marazul.support.FleetFixtures;
import pt.marazul.support.TestcontainersConfiguration;

/** Liga o booking à frota real: a reserva imediata só muda o estado da bicicleta quando é aceite. */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class BookingOnFleetIT {
    @Autowired ReservationService reservations;
    @Autowired FleetApi fleet;
    @Autowired ApplicationEventPublisher events;
    @Autowired Clock clock;
    @Autowired GuestDirectory directory;
    @Autowired CodeHasher hasher;

    /** Hóspede adulta com estadia ativa à data do relógio. */
    private String marta() {
        Instant now = clock.instant();
        Stay stay = new Stay(UUID.randomUUID(), "ref-" + UUID.randomUUID(), now.minus(Duration.ofDays(1)), now.plus(Duration.ofDays(5)));
        directory.save(stay);
        UUID id = UUID.randomUUID();
        directory.save(new Guest(id, stay.id(), "marta-" + id, "Marta", LocalDate.of(1990, 4, 12), hasher.hash("CODE-" + id), null, null));
        return id.toString();
    }

    private void assertRefusedWithBr1(UUID vehicleId) {
        assertThatThrownBy(() -> reservations.reserveNow(vehicleId, marta(), "tok_visa"))
                .isInstanceOfSatisfying(BusinessRuleViolation.class, e -> assertThat(e.rule()).isEqualTo("BR1"));
    }

    private VehicleView.Status statusInFleet(UUID id) {
        return fleet.findById(id).orElseThrow().status();
    }

    @Test
    void aVehicleInMaintenanceIsRefusedWithBr1() {
        UUID id = FleetFixtures.availableVehicle(fleet, events, 80);
        fleet.sendToMaintenance(id);

        assertRefusedWithBr1(id);
        assertThat(statusInFleet(id)).isEqualTo(VehicleView.Status.MAINTENANCE);
    }

    @Test
    void anAvailableVehicleWithoutReadingsIsRefusedWithBr1() {
        UUID id = FleetFixtures.activeVehicle(fleet).id();

        assertRefusedWithBr1(id);
        assertThat(statusInFleet(id)).isEqualTo(VehicleView.Status.AVAILABLE);
    }

    @ParameterizedTest
    @CsvSource({"24,false", "25,true", "26,true"})
    void batteryBoundaryOf25PercentDecidesTheReservation(int battery, boolean accepted) {
        UUID id = FleetFixtures.availableVehicle(fleet, events, battery);

        if (accepted) {
            assertThat(reservations.reserveNow(id, marta(), "tok_visa").vehicleId()).isEqualTo(id);
        } else {
            assertRefusedWithBr1(id);
            assertThat(statusInFleet(id)).isEqualTo(VehicleView.Status.AVAILABLE);
        }
    }

    @Test
    void aSuccessfulReservationLeavesTheVehicleReservedInTheFleet() {
        UUID id = FleetFixtures.availableVehicle(fleet, events, 80);

        assertThat(reservations.reserveNow(id, marta(), "tok_visa").vehicleId()).isEqualTo(id);

        assertThat(statusInFleet(id)).isEqualTo(VehicleView.Status.RESERVED);
    }
}
