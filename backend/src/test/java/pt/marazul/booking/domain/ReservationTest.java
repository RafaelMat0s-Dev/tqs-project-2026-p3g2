package pt.marazul.booking.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import pt.marazul.shared.domain.BusinessRuleConflict;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ReservationTest {
    private static final Instant NOW = Instant.parse("2026-11-20T09:00:00Z");
    private static final String OWNER = "marta";
    private static final String OTHER_GUEST = "pedro";
    private static final Instant STARTS_AT = Instant.parse("2026-12-10T10:00:00Z");
    private static final Instant ENDS_AT = Instant.parse("2026-12-10T14:00:00Z");

    private Reservation reservation(Reservation.Status status) {
        return new Reservation(UUID.randomUUID(), UUID.randomUUID(), OWNER, STARTS_AT, STARTS_AT.plusSeconds(900), ENDS_AT,
                status, 2500, "sim_1", 1);
    }

    @ParameterizedTest(name = "janela {0} min, duração {1} min -> expira +{0}, termina +{1}")
    @CsvSource({"15, 240", "1, 30", "30, 480"})
    void immediateComputesExpiryAndEndFromTheWindowAndMaxDuration(int window, int max) {
        Reservation r = Reservation.immediate(UUID.randomUUID(), UUID.randomUUID(), "marta", NOW,
                Duration.ofMinutes(window), Duration.ofMinutes(max), 2500, 3);

        assertThat(r.startsAt()).isEqualTo(NOW);
        assertThat(r.expiresAt()).isEqualTo(NOW.plus(Duration.ofMinutes(window)));
        assertThat(r.endsAt()).isEqualTo(NOW.plus(Duration.ofMinutes(max)));
    }

    @Test
    void immediateStartsReservedWithDepositAndContractVersionAndNoAuthorizationYet() {
        Reservation r = Reservation.immediate(UUID.randomUUID(), UUID.randomUUID(), "marta", NOW,
                Duration.ofMinutes(15), Duration.ofMinutes(240), 2500, 3);

        assertThat(r.status()).isEqualTo(Reservation.Status.RESERVED);
        assertThat(r.depositCents()).isEqualTo(2500);
        assertThat(r.contractVersion()).isEqualTo(3);
        assertThat(r.paymentAuthorizationId()).isNull();
        assertThat(r.cancelledAt()).isNull();
        assertThat(r.withAuthorization("sim_1").paymentAuthorizationId()).isEqualTo("sim_1");
    }

    @ParameterizedTest(name = "janela {0} min, duração {1} min -> levantamento até +{0}, fim em +{1}")
    @CsvSource({"15, 240", "1, 30", "30, 480"})
    void scheduledComputesTheWindowAndTheEndFromTheStartAndTheContract(int window, int max) {
        Reservation r = Reservation.scheduled(UUID.randomUUID(), UUID.randomUUID(), "marta", STARTS_AT,
                Duration.ofMinutes(window), Duration.ofMinutes(max), 2500, 3);

        assertThat(r.status()).isEqualTo(Reservation.Status.RESERVED);
        assertThat(r.startsAt()).isEqualTo(STARTS_AT);
        assertThat(r.expiresAt()).isEqualTo(STARTS_AT.plus(Duration.ofMinutes(window)));
        assertThat(r.endsAt()).isEqualTo(STARTS_AT.plus(Duration.ofMinutes(max)));
        assertThat(r.contractVersion()).isEqualTo(3);
        assertThat(r.paymentAuthorizationId()).isNull();
    }

    @Test
    void exposesItsPeriod() {
        assertThat(reservation(Reservation.Status.RESERVED).period()).isEqualTo(new ReservationPeriod(STARTS_AT, ENDS_AT));
    }

    @ParameterizedTest(name = "{0} ocupa o calendário = {1}")
    @CsvSource({"RESERVED, true", "CONVERTED, true", "EXPIRED, false", "CANCELLED, false"})
    void onlyReservedAndConvertedOccupyTheCalendar(Reservation.Status status, boolean occupies) {
        assertThat(reservation(status).occupiesCalendar()).isEqualTo(occupies);
    }

    @ParameterizedTest(name = "{0} às {1} segura o veículo = {2}")
    @CsvSource({
            "RESERVED, 2026-12-10T09:59:59Z, false",
            "RESERVED, 2026-12-10T10:00:00Z, true",
            "CONVERTED, 2026-12-10T10:00:00Z, false",
            "EXPIRED, 2026-12-10T10:00:00Z, false",
            "CANCELLED, 2026-12-10T10:00:00Z, false"
    })
    void holdsTheVehicleOnlyFromTheStartOfAReservedReservation(Reservation.Status status, Instant now, boolean holds) {
        assertThat(reservation(status).holdsVehicleAt(now)).isEqualTo(holds);
    }

    @Test
    void theOwnerCancelsOneSecondBeforeTheStartAndTheInstantIsRecorded() {
        Instant now = STARTS_AT.minusSeconds(1);

        Reservation cancelled = reservation(Reservation.Status.RESERVED).cancelBy(OWNER, now);

        assertThat(cancelled.status()).isEqualTo(Reservation.Status.CANCELLED);
        assertThat(cancelled.cancelledAt()).isEqualTo(now);
        assertThat(cancelled.paymentAuthorizationId()).isEqualTo("sim_1");
    }

    @ParameterizedTest(name = "{0} s depois do início, com a janela de 900 s: cancela")
    @CsvSource({"0", "899", "900"})
    void theOwnerCancelsInsideThePickupWindow(long secondsAfterStart) {
        Reservation cancelled = reservation(Reservation.Status.RESERVED)
                .cancelBy(OWNER, STARTS_AT.plusSeconds(secondsAfterStart));

        assertThat(cancelled.status()).isEqualTo(Reservation.Status.CANCELLED);
    }

    @Test
    void cancellingAfterThePickupWindowClosedIsAConflict() {
        assertThatThrownBy(() -> reservation(Reservation.Status.RESERVED).cancelBy(OWNER, STARTS_AT.plusSeconds(901)))
                .isInstanceOfSatisfying(BusinessRuleConflict.class,
                        error -> assertThat(error.rule()).isEqualTo("RESERVATION_LIFECYCLE"));
    }

    @ParameterizedTest(name = "cancelar uma reserva {0} é recusado")
    @EnumSource(value = Reservation.Status.class, names = {"CONVERTED", "EXPIRED", "CANCELLED"})
    void onlyAReservedReservationCanBeCancelled(Reservation.Status status) {
        assertThatThrownBy(() -> reservation(status).cancelBy(OWNER, STARTS_AT.minusSeconds(1)))
                .isInstanceOfSatisfying(BusinessRuleConflict.class,
                        error -> assertThat(error.rule()).isEqualTo("RESERVATION_LIFECYCLE"));
    }

    @Test
    void anotherGuestCannotCancel() {
        assertThatThrownBy(() -> reservation(Reservation.Status.RESERVED).cancelBy(OTHER_GUEST, STARTS_AT.minusSeconds(1)))
                .isInstanceOf(NotReservationOwner.class)
                .hasMessage("Esta reserva pertence a outro hóspede.");
    }

    @ParameterizedTest(name = "{0} s depois do início: o sistema cancela e regista o instante")
    @CsvSource({"-3600", "0", "901"})
    void theSystemCancelsAConfirmedReservationEvenAfterThePickupWindow(long secondsAfterStart) {
        Instant now = STARTS_AT.plusSeconds(secondsAfterStart);

        Reservation cancelled = reservation(Reservation.Status.RESERVED).cancelBySystem(now);

        assertThat(cancelled.status()).isEqualTo(Reservation.Status.CANCELLED);
        assertThat(cancelled.cancelledAt()).isEqualTo(now);
        assertThat(cancelled.paymentAuthorizationId()).isEqualTo("sim_1");
    }

    @ParameterizedTest(name = "o sistema não cancela uma reserva {0}")
    @EnumSource(value = Reservation.Status.class, names = {"CONVERTED", "EXPIRED", "CANCELLED"})
    void theSystemOnlyCancelsAConfirmedReservation(Reservation.Status status) {
        assertThatThrownBy(() -> reservation(status).cancelBySystem(STARTS_AT))
                .isInstanceOfSatisfying(BusinessRuleConflict.class,
                        error -> assertThat(error.rule()).isEqualTo("RESERVATION_LIFECYCLE"));
    }

    @Test
    void ownershipIsCheckedBeforeTheState() {
        assertThatThrownBy(() -> reservation(Reservation.Status.CONVERTED).cancelBy(OTHER_GUEST, STARTS_AT))
                .isInstanceOf(NotReservationOwner.class);
    }

    @Test
    void aTripInProgressIsCompletedWhenTheBikeIsReturned() {
        assertThat(reservation(Reservation.Status.CONVERTED).complete().status()).isEqualTo(Reservation.Status.COMPLETED);
        assertThat(reservation(Reservation.Status.COMPLETED).occupiesCalendar()).isFalse();
    }

    @ParameterizedTest
    @EnumSource(value = Reservation.Status.class, names = {"RESERVED", "EXPIRED", "CANCELLED", "COMPLETED"})
    void onlyATripInProgressCanBeCompleted(Reservation.Status status) {
        assertThatThrownBy(() -> reservation(status).complete()).isInstanceOf(ReservationLifecycleConflict.class);
    }
}
