package pt.marazul.booking.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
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
    void findsOnlyTheConfirmedReservationsOfTheBike() {
        UUID vehicle = UUID.randomUUID();
        Reservation now = repository.insert(reservation(vehicle, "marta", T09, T13, Status.RESERVED));
        Reservation later = repository.insert(reservation(vehicle, "pedro", T13, T17, Status.RESERVED));
        repository.insert(reservation(vehicle, "duarte", T17, T17.plusSeconds(3600), Status.CONVERTED));
        repository.insert(reservation(vehicle, "ines", T09.minusSeconds(7200), T09, Status.EXPIRED));
        repository.insert(reservation(UUID.randomUUID(), "rui", T09, T13, Status.RESERVED));

        assertThat(repository.findReservedForVehicle(vehicle)).extracting(Reservation::id)
                .containsExactlyInAnyOrder(now.id(), later.id());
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

    private static final Instant D10 = Instant.parse("2026-12-10T10:00:00Z");
    private static final Duration MAXIMUM = Duration.ofMinutes(240);

    private Reservation scheduled(UUID vehicle, String guest, Instant start) {
        return Reservation.scheduled(UUID.randomUUID(), vehicle, guest, start, Duration.ofMinutes(15), MAXIMUM, 2500, 3);
    }

    @ParameterizedTest(name = "reserva a partir das {0} sobre [10h00, 14h00[: aceite = {1}")
    @CsvSource({"2026-12-10T13:59:00Z, false", "2026-12-10T14:00:00Z, true", "2026-12-10T06:00:00Z, true", "2026-12-10T06:01:00Z, false"})
    void theExclusionConstraintFollowsTheHalfOpenBoundaries(Instant candidateStart, boolean accepted) {
        UUID vehicle = UUID.randomUUID();
        repository.insert(scheduled(vehicle, "marta", D10));

        if (accepted) {
            assertThatCode(() -> repository.insert(scheduled(vehicle, "pedro", candidateStart))).doesNotThrowAnyException();
        } else {
            assertThatThrownBy(() -> repository.insert(scheduled(vehicle, "pedro", candidateStart)))
                    .isInstanceOf(ReservationConflict.class)
                    .hasFieldOrPropertyWithValue("rule", "BR7");
        }
    }

    @Test
    void aCancelledReservationBlocksNeitherTheVehicleNorTheGuest() {
        UUID vehicle = UUID.randomUUID();
        Reservation cancelled = repository.insert(scheduled(vehicle, "marta", D10).cancelBy("marta", D10.minusSeconds(60)));

        assertThatCode(() -> repository.insert(scheduled(vehicle, "pedro", D10))).doesNotThrowAnyException();
        assertThatCode(() -> repository.insert(scheduled(UUID.randomUUID(), "marta", D10))).doesNotThrowAnyException();
        assertThat(repository.findOverlapping(vehicle, D10, D10.plus(MAXIMUM))).extracting(Reservation::id)
                .doesNotContain(cancelled.id());
        assertThat(repository.findActiveForGuest("marta")).map(Reservation::id).isPresent().get().isNotEqualTo(cancelled.id());
    }

    @Test
    void cancellingPersistsTheStatusAndTheCancellationInstant() {
        Reservation saved = repository.insert(scheduled(UUID.randomUUID(), "marta", D10).withAuthorization("sim_1"));
        Instant cancelledAt = D10.minusSeconds(3600);

        repository.update(saved.cancelBy("marta", cancelledAt));

        assertThat(repository.findById(saved.id())).hasValueSatisfying(r -> {
            assertThat(r.status()).isEqualTo(Status.CANCELLED);
            assertThat(r.cancelledAt()).isEqualTo(cancelledAt);
            assertThat(r.paymentAuthorizationId()).isEqualTo("sim_1");
        });
    }

    @Test
    void findForGuestReturnsTheActiveReservationAndNeitherCancelledNorExpiredNorOthers() {
        Reservation later = repository.insert(scheduled(UUID.randomUUID(), "marta", D10.plus(Duration.ofDays(2))));
        repository.insert(scheduled(UUID.randomUUID(), "marta", D10).cancelBy("marta", D10.minusSeconds(60)));
        repository.insert(reservation(UUID.randomUUID(), "marta", D10.minus(Duration.ofDays(3)), D10.minus(Duration.ofDays(3)).plus(MAXIMUM), Status.EXPIRED));
        repository.insert(scheduled(UUID.randomUUID(), "pedro", D10));

        assertThat(repository.findForGuest("marta")).extracting(Reservation::id).containsExactly(later.id());
    }

    @Test
    void findOccupyingBetweenReturnsReservedAndConvertedThatOverlapTheInterval() {
        Reservation overlapping = repository.insert(scheduled(UUID.randomUUID(), "marta", D10));
        Reservation converted = repository.insert(reservation(UUID.randomUUID(), "rui", D10.minusSeconds(3600), D10.plus(MAXIMUM), Status.CONVERTED));
        repository.insert(scheduled(UUID.randomUUID(), "pedro", D10.plus(MAXIMUM)));
        repository.insert(scheduled(UUID.randomUUID(), "nidia", D10).cancelBy("nidia", D10.minusSeconds(60)));

        List<Reservation> found = repository.findOccupyingBetween(D10, D10.plus(MAXIMUM));

        assertThat(found).extracting(Reservation::id).containsExactlyInAnyOrder(overlapping.id(), converted.id());
    }

    @Test
    void findReservedInPickupWindowIncludesTheStartInstantAndExcludesTheExpiryInstant() {
        Reservation atStart = repository.insert(scheduled(UUID.randomUUID(), "marta", D10));
        repository.insert(scheduled(UUID.randomUUID(), "pedro", D10.plusSeconds(1)));
        repository.insert(reservation(UUID.randomUUID(), "rui", D10, D10.plus(MAXIMUM), Status.CONVERTED));

        assertThat(repository.findReservedInPickupWindow(D10)).extracting(Reservation::id).containsExactly(atStart.id());
        assertThat(repository.findReservedInPickupWindow(atStart.expiresAt().minusSeconds(1))).extracting(Reservation::id).contains(atStart.id());
        assertThat(repository.findReservedInPickupWindow(atStart.expiresAt())).extracting(Reservation::id).doesNotContain(atStart.id());
    }
}
