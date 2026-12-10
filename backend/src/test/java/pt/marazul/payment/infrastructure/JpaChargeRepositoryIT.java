package pt.marazul.payment.infrastructure;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import pt.marazul.payment.application.ChargeAlreadyRecorded;
import pt.marazul.payment.application.ChargeRepository;
import pt.marazul.payment.domain.ChargeStatus;
import pt.marazul.payment.domain.DepositSettlement;
import pt.marazul.payment.domain.GuestCharge;
import pt.marazul.support.TestcontainersConfiguration;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class JpaChargeRepositoryIT {
    private static final Instant AT = Instant.parse("2026-12-07T19:00:00Z");

    @Autowired
    ChargeRepository repository;

    @Autowired
    JdbcTemplate jdbc;

    private final String guest = "duarte-" + UUID.randomUUID();

    private GuestCharge charge(long chargeCents, boolean extraCharged, Instant at) {
        return GuestCharge.settled(UUID.randomUUID(), guest, DepositSettlement.of(chargeCents, 2500), extraCharged, at);
    }

    @Test
    void aPendingChargeIsStoredAndReadBack() {
        GuestCharge pending = repository.insert(charge(5600, false, AT));

        assertThat(repository.findByTripId(pending.tripId())).contains(pending);
        assertThat(pending.status()).isEqualTo(ChargeStatus.PENDING);
        assertThat(pending.pendingCents()).isEqualTo(3100);
    }

    @Test
    void theGuestsChargesComeNewestFirst() {
        GuestCharge older = repository.insert(charge(250, true, AT));
        GuestCharge newer = repository.insert(charge(5600, true, AT.plus(1, ChronoUnit.HOURS)));
        repository.insert(GuestCharge.settled(UUID.randomUUID(), "outro-" + UUID.randomUUID(),
                DepositSettlement.of(250, 2500), true, AT));

        assertThat(repository.findByGuest(guest)).containsExactly(newer, older);
    }

    @Test
    void aSecondChargeForTheSameTripIsRefused() {
        GuestCharge first = repository.insert(charge(250, true, AT));
        GuestCharge again = new GuestCharge(first.tripId(), guest, DepositSettlement.of(255, 2500),
                ChargeStatus.CAPTURED, AT);

        assertThatThrownBy(() -> repository.insert(again)).isInstanceOf(ChargeAlreadyRecorded.class);
        assertThat(repository.findByTripId(first.tripId())).contains(first);
    }

    @Test
    void theDatabaseRefusesACaptureAboveTheDeposit() {
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO payment_charge (trip_id, guest_id, charge_cents, deposit_cents, captured_cents,
                    released_cents, extra_cents, status, settled_at)
                VALUES (?, ?, 5600, 2500, 5600, -3100, 0, 'CAPTURED', now())""", UUID.randomUUID(), guest))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void theDatabaseRefusesAnUnknownStatus() {
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO payment_charge (trip_id, guest_id, charge_cents, deposit_cents, captured_cents,
                    released_cents, extra_cents, status, settled_at)
                VALUES (?, ?, 250, 2500, 250, 2250, 0, 'REFUNDED', now())""", UUID.randomUUID(), guest))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
