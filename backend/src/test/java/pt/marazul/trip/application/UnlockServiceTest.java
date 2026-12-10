package pt.marazul.trip.application;

import org.junit.jupiter.api.Test;
import pt.marazul.shared.domain.BusinessRuleViolation;
import pt.marazul.trip.domain.Trip;
import pt.marazul.trip.domain.TripRuleViolation;
import pt.marazul.trip.infrastructure.InMemoryTripRepository;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UnlockServiceTest {
    private static final Instant START = Instant.parse("2026-12-01T15:02:00Z");
    private static final String HUB = "hotel-alvina-mar";
    private static final String VIEWPOINT = "miradouro-costa-norte";
    private static final String BEACH = "praia-da-ribeira";
    private static final FleetVehiclePort BIKE_B17 = vehicleId -> Optional.of(new FleetVehiclePort.TripVehicle("B-17", HUB));
    private static final DestinationPort KNOWN = Set.of(VIEWPOINT, BEACH)::contains;
    private static final ReturnDeadlinePort DEADLINES = version -> version == 2
            ? new ReturnDeadlinePort.Terms(LocalTime.of(19, 0), 12)
            : new ReturnDeadlinePort.Terms(LocalTime.of(18, 0), 15);

    private final FakeReservationPort reservations = new FakeReservationPort();
    private final InMemoryTripRepository trips = new InMemoryTripRepository();

    private UnlockService serviceAt(String instant) {
        return serviceAt(instant, new FakeAutonomyPort(null));
    }

    private UnlockService serviceAt(String instant, FakeAutonomyPort autonomy) {
        return new UnlockService(reservations, () -> Duration.ofMinutes(15), trips, BIKE_B17, KNOWN, autonomy,
                DEADLINES, Clock.fixed(Instant.parse(instant), ZoneOffset.UTC));
    }

    @Test
    void unlockingOnTheLastSecondOfTheWindowStartsTheTrip() {
        UUID id = reservations.add("marta", START, ReservationSnapshot.State.RESERVED);

        Trip trip = serviceAt("2026-12-01T15:17:00Z").unlock(id, "marta", null);

        assertThat(trip.reservationId()).isEqualTo(id);
        assertThat(trip.startedAt()).isEqualTo(Instant.parse("2026-12-01T15:17:00Z"));
        assertThat(reservations.unlocked).containsExactly(id);
    }

    @Test
    void unlockingOnTheStartInstantStartsTheTrip() {
        UUID id = reservations.add("marta", START, ReservationSnapshot.State.RESERVED);

        Trip trip = serviceAt("2026-12-01T15:02:00Z").unlock(id, "marta", null);

        assertThat(trip.startedAt()).isEqualTo(START);
        assertThat(reservations.unlocked).containsExactly(id);
    }

    @Test
    void unlockingOneSecondBeforeTheStartIsRefusedWithBr6AndKeepsTheReservation() {
        UUID id = reservations.add("marta", START, ReservationSnapshot.State.RESERVED);
        List<Trip> saved = new ArrayList<>();
        UnlockService service = new UnlockService(reservations, () -> Duration.ofMinutes(15),
                new InMemoryTripRepository() {
                    @Override
                    public Trip save(Trip trip) {
                        saved.add(trip);
                        return super.save(trip);
                    }
                }, BIKE_B17, KNOWN, new FakeAutonomyPort(null), DEADLINES,
                Clock.fixed(Instant.parse("2026-12-01T15:01:59Z"), ZoneId.of("Europe/Lisbon")));

        assertThatThrownBy(() -> service.unlock(id, "marta", null))
                .isInstanceOfSatisfying(TripRuleViolation.class, e -> {
                    assertThat(e.rule()).isEqualTo("BR6");
                    assertThat(e.getMessage())
                            .isEqualTo("A janela de levantamento abre a 01/12 às 15:02. Tente novamente a essa hora.");
                });
        assertThat(reservations.expired).isEmpty();
        assertThat(reservations.unlocked).isEmpty();
        assertThat(saved).isEmpty();
    }

    @Test
    void unlockingOneSecondLateExpiresTheReservationWithBr6() {
        UUID id = reservations.add("marta", START, ReservationSnapshot.State.RESERVED);

        assertThatThrownBy(() -> serviceAt("2026-12-01T15:17:01Z").unlock(id, "marta", null))
                .isInstanceOfSatisfying(TripRuleViolation.class, e -> assertThat(e.rule()).isEqualTo("BR6"));
        assertThat(reservations.expired).containsExactly(id);
        assertThat(reservations.unlocked).isEmpty();
    }

    @Test
    void anAlreadyExpiredReservationIsRejectedWithBr6() {
        UUID id = reservations.add("marta", START, ReservationSnapshot.State.EXPIRED);

        assertThatThrownBy(() -> serviceAt("2026-12-01T15:30:00Z").unlock(id, "marta", null))
                .isInstanceOfSatisfying(TripRuleViolation.class, e -> assertThat(e.rule()).isEqualTo("BR6"));
        assertThat(reservations.expired).isEmpty();
    }

    @Test
    void aGuestCannotUnlockAnotherGuestsReservation() {
        UUID id = reservations.add("pedro", START, ReservationSnapshot.State.RESERVED);

        assertThatThrownBy(() -> serviceAt("2026-12-01T15:05:00Z").unlock(id, "marta", null))
                .isInstanceOf(NotTheGuestsReservation.class);
        assertThat(reservations.unlocked).isEmpty();
    }

    @Test
    void anUnknownOrAlreadyUnlockedReservationIsNotFound() {
        UUID converted = reservations.add("marta", START, ReservationSnapshot.State.CONVERTED);
        UnlockService service = serviceAt("2026-12-01T15:05:00Z");

        assertThatThrownBy(() -> service.unlock(UUID.randomUUID(), "marta", null)).isInstanceOf(ReservationNotFound.class);
        assertThatThrownBy(() -> service.unlock(converted, "marta", null)).isInstanceOf(ReservationNotFound.class);
        UUID completed = reservations.add("marta", START, ReservationSnapshot.State.COMPLETED);
        assertThatThrownBy(() -> service.unlock(completed, "marta", null)).isInstanceOf(ReservationNotFound.class);
    }

    @Test
    void theTripKeepsTheBikeCodeAndTheOriginHubAndHasNoRequirementWithoutADestination() {
        UUID id = reservations.add("marta", START, ReservationSnapshot.State.RESERVED);
        FakeAutonomyPort autonomy = new FakeAutonomyPort(new BigDecimal("24.3"));

        Trip trip = serviceAt("2026-12-01T15:05:00Z", autonomy).unlock(id, "marta", null);

        assertThat(trip.vehicleCode()).isEqualTo("B-17");
        assertThat(trip.originHubCode()).isEqualTo(HUB);
        assertThat(trip.destinationCode()).isNull();
        assertThat(trip.returnRequiredPercentage()).isNull();
        assertThat(autonomy.asked).isEmpty();
        assertThat(trips.findById(trip.id())).contains(trip);
    }

    @Test
    void aPointOfInterestDestinationStoresTheReturnRequirementFromTheAutonomy() {
        UUID id = reservations.add("marta", START, ReservationSnapshot.State.RESERVED);
        FakeAutonomyPort autonomy = new FakeAutonomyPort(new BigDecimal("24.3"));

        Trip trip = serviceAt("2026-12-01T15:05:00Z", autonomy).unlock(id, "marta", VIEWPOINT);

        assertThat(trip.destinationCode()).isEqualTo(VIEWPOINT);
        assertThat(trip.returnRequiredPercentage()).isEqualByComparingTo("24.3");
        assertThat(autonomy.asked).containsExactly(VIEWPOINT + ">" + HUB);
        assertThat(reservations.unlocked).containsExactly(id);
    }

    @Test
    void aDestinationWithAHubStoresNoRequirement() {
        UUID id = reservations.add("marta", START, ReservationSnapshot.State.RESERVED);

        Trip trip = serviceAt("2026-12-01T15:05:00Z").unlock(id, "marta", BEACH);

        assertThat(trip.destinationCode()).isEqualTo(BEACH);
        assertThat(trip.returnRequiredPercentage()).isNull();
    }

    @Test
    void anUnknownDestinationIsRefusedBeforeTheReservationIsTouched() {
        UUID id = reservations.add("marta", START, ReservationSnapshot.State.RESERVED);

        assertThatThrownBy(() -> serviceAt("2026-12-01T15:05:00Z").unlock(id, "marta", "sitio-desconhecido"))
                .isInstanceOf(UnknownDestination.class).hasMessage("Destino desconhecido.");
        assertThat(reservations.unlocked).isEmpty();
        assertThat(reservations.expired).isEmpty();
    }

    @Test
    void aReservationWhoseBikeIsMissingFromTheFleetIsNotUnlocked() {
        UUID id = reservations.add("marta", START, ReservationSnapshot.State.RESERVED);
        UnlockService service = new UnlockService(reservations, () -> Duration.ofMinutes(15), trips,
                vehicleId -> Optional.empty(), KNOWN, new FakeAutonomyPort(null), DEADLINES,
                Clock.fixed(Instant.parse("2026-12-01T15:05:00Z"), ZoneOffset.UTC));

        assertThatThrownBy(() -> service.unlock(id, "marta", null)).isInstanceOf(IllegalStateException.class);
        assertThat(reservations.unlocked).isEmpty();
    }

    @Test
    void aPointOfInterestChecksTheDeadlineOfTheContractVersionOfTheReservation() {
        UUID id = reservations.add("marta", START, ReservationSnapshot.State.RESERVED, 2);
        FakeAutonomyPort autonomy = new FakeAutonomyPort(new BigDecimal("24.3"));
        UnlockService service = new UnlockService(reservations, () -> Duration.ofMinutes(15), trips, BIKE_B17, KNOWN,
                autonomy, DEADLINES, Clock.fixed(Instant.parse("2026-12-01T15:05:00Z"), ZoneId.of("Europe/Lisbon")));

        service.unlock(id, "marta", VIEWPOINT);

        assertThat(autonomy.deadlineChecks).containsExactly(
                HUB + ">" + VIEWPOINT + " 2026-12-01T15:05:00Z 19:00 12 km/h Europe/Lisbon");
    }

    @Test
    void aReservationOfTheFirstContractUsesTheDeadlineAt18h00AndTheSpeedAt15() {
        UUID id = reservations.add("marta", START, ReservationSnapshot.State.RESERVED, 1);
        FakeAutonomyPort autonomy = new FakeAutonomyPort(null);

        serviceAt("2026-12-01T15:05:00Z", autonomy).unlock(id, "marta", VIEWPOINT);

        assertThat(autonomy.deadlineChecks).containsExactly(
                HUB + ">" + VIEWPOINT + " 2026-12-01T15:05:00Z 18:00 15 km/h Z");
    }

    @Test
    void aReturnPastTheDeadlineRefusesTheUnlockWithBr5AndKeepsTheReservation() {
        UUID id = reservations.add("marta", START, ReservationSnapshot.State.RESERVED);
        FakeAutonomyPort autonomy = new FakeAutonomyPort(new BigDecimal("24.3")).refusingTheDeadline();

        assertThatThrownBy(() -> serviceAt("2026-12-01T15:05:00Z", autonomy).unlock(id, "marta", VIEWPOINT))
                .isInstanceOfSatisfying(BusinessRuleViolation.class, e -> assertThat(e.rule()).isEqualTo("BR5"));
        assertThat(reservations.unlocked).isEmpty();
        assertThat(reservations.expired).isEmpty();
        assertThat(trips.findLatestOfVehicle("B-17")).isEmpty();
    }

    @Test
    void withoutADestinationTheDeadlineIsNotChecked() {
        UUID id = reservations.add("marta", START, ReservationSnapshot.State.RESERVED);
        FakeAutonomyPort autonomy = new FakeAutonomyPort(null).refusingTheDeadline();

        Trip trip = serviceAt("2026-12-01T15:05:00Z", autonomy).unlock(id, "marta", null);

        assertThat(trip.reservationId()).isEqualTo(id);
        assertThat(autonomy.deadlineChecks).isEmpty();
    }
}
