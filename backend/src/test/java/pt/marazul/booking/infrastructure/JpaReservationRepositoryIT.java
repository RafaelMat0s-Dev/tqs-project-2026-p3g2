package pt.marazul.booking.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import pt.marazul.booking.application.ReservationRepository;
import pt.marazul.booking.domain.Reservation;
import pt.marazul.booking.domain.Reservation.Status;
import pt.marazul.booking.domain.ReservationConflict;
import pt.marazul.booking.domain.ReservationRuleViolation;
import pt.marazul.support.TestcontainersConfiguration;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class JpaReservationRepositoryIT {
    private static final Instant T09 = Instant.parse("2026-11-20T09:00:00Z");
    private static final Instant T13 = Instant.parse("2026-11-20T13:00:00Z");
    private static final Instant T17 = Instant.parse("2026-11-20T17:00:00Z");

    @Autowired ReservationRepository repository;
    @Autowired JdbcTemplate jdbc;

    @BeforeEach
    void cleanTable() {
        jdbc.update("delete from booking_reservation");
    }

    private Reservation reservation(UUID vehicle, String guest, Instant from, Instant to, Status status) {
        return new Reservation(UUID.randomUUID(), vehicle, guest, from, from.plusSeconds(900), to, status, 5000L, "AUTH-" + guest, 3);
    }

    @Test
    void overlappingActiveReservationsOfTheSameVehicleConflictOnBr7() {
        UUID vehicle = UUID.randomUUID();
        repository.insert(reservation(vehicle, "marta", T09, T13, Status.RESERVED));

        assertThatThrownBy(() -> repository.insert(reservation(vehicle, "duarte", T09.plusSeconds(3600), T17, Status.RESERVED)))
                .isInstanceOf(ReservationConflict.class)
                .hasFieldOrPropertyWithValue("rule", "BR7");
    }

    @Test
    void adjacentReservationsOfTheSameVehicleAreBothAccepted() {
        UUID vehicle = UUID.randomUUID();
        repository.insert(reservation(vehicle, "marta", T09, T13, Status.RESERVED));

        assertThatCode(() -> repository.insert(reservation(vehicle, "duarte", T13, T17, Status.RESERVED))).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @EnumSource(value = Status.class, names = {"RESERVED", "CONVERTED"})
    void secondActiveReservationOfTheSameGuestViolatesBr8(Status existing) {
        repository.insert(reservation(UUID.randomUUID(), "marta", T09, T13, existing));

        assertThatThrownBy(() -> repository.insert(reservation(UUID.randomUUID(), "marta", T13, T17, Status.RESERVED)))
                .isInstanceOf(ReservationRuleViolation.class)
                .hasFieldOrPropertyWithValue("rule", "BR8");
    }

    @Test
    void expiredReservationBlocksNeitherVehicleNorGuest() {
        UUID vehicle = UUID.randomUUID();
        repository.insert(reservation(vehicle, "marta", T09, T13, Status.EXPIRED));

        assertThatCode(() -> repository.insert(reservation(vehicle, "marta", T09, T13, Status.RESERVED))).doesNotThrowAnyException();
    }

    @Test
    void convertedReservationStillBlocksTheVehicle() {
        UUID vehicle = UUID.randomUUID();
        repository.insert(reservation(vehicle, "marta", T09, T13, Status.CONVERTED));

        assertThatThrownBy(() -> repository.insert(reservation(vehicle, "duarte", T09, T13, Status.RESERVED)))
                .isInstanceOf(ReservationConflict.class);
    }

    @Test
    void findActiveForGuestReturnsTheActiveOneAndNothingForExpired() {
        Reservation active = repository.insert(reservation(UUID.randomUUID(), "marta", T09, T13, Status.RESERVED));
        repository.insert(reservation(UUID.randomUUID(), "rui", T09, T13, Status.EXPIRED));

        assertThat(repository.findActiveForGuest("marta")).map(Reservation::id).contains(active.id());
        assertThat(repository.findActiveForGuest("rui")).isEmpty();
    }

    @Test
    void findReservedStartedBeforeReturnsOnlyReservedStartingEarlier() {
        Reservation early = repository.insert(reservation(UUID.randomUUID(), "marta", T09, T13, Status.RESERVED));
        repository.insert(reservation(UUID.randomUUID(), "duarte", T13, T17, Status.RESERVED));
        repository.insert(reservation(UUID.randomUUID(), "rui", T09, T13, Status.CONVERTED));

        assertThat(repository.findReservedStartedBefore(T13)).extracting(Reservation::id).containsExactly(early.id());
    }

    @Test
    void updateChangesStatusAndAuthorization() {
        Reservation saved = repository.insert(reservation(UUID.randomUUID(), "marta", T09, T13, Status.RESERVED));

        repository.update(saved.withStatus(Status.CONVERTED).withAuthorization("AUTH-NEW"));

        assertThat(repository.findById(saved.id())).hasValueSatisfying(r -> {
            assertThat(r.status()).isEqualTo(Status.CONVERTED);
            assertThat(r.paymentAuthorizationId()).isEqualTo("AUTH-NEW");
        });
    }

    @Test
    void deleteRemovesTheReservation() {
        Reservation saved = repository.insert(reservation(UUID.randomUUID(), "marta", T09, T13, Status.RESERVED));

        repository.delete(saved.id());

        assertThat(repository.findById(saved.id())).isEmpty();
    }

    @Test
    void findByIdRoundTripsAllFields() {
        Reservation original = reservation(UUID.randomUUID(), "marta", T09, T17, Status.RESERVED);
        repository.insert(original);

        assertThat(repository.findById(original.id())).contains(original);
    }
}
