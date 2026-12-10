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
import pt.marazul.payment.domain.SettlementPolicy;
import pt.marazul.support.TestcontainersConfiguration;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(properties = "marazul.payment.settlement.retry-interval=1h")
@Import(TestcontainersConfiguration.class)
class JpaChargeRepositoryIT {
    private static final Instant AT = Instant.parse("2020-01-07T19:00:00Z");
    private static final SettlementPolicy POLICY = new SettlementPolicy(3, Duration.ofMinutes(2));

    @Autowired
    ChargeRepository repository;

    @Autowired
    JdbcTemplate jdbc;

    private final String guest = "duarte-" + UUID.randomUUID();

    private GuestCharge opened(long chargeCents, Instant at) {
        return GuestCharge.open(UUID.randomUUID(), guest, "sim_" + UUID.randomUUID(),
                DepositSettlement.of(chargeCents, 2500), at, POLICY);
    }

    @Test
    void anOpenChargeIsStoredAndUpdatedToPending() {
        GuestCharge opened = repository.insert(opened(5600, AT));
        GuestCharge pending = opened.settled(false, AT.plusSeconds(1));

        assertThat(repository.findByTripId(opened.tripId())).contains(opened);
        assertThat(repository.update(pending)).isTrue();

        assertThat(repository.findByTripId(opened.tripId())).contains(pending);
        assertThat(pending.pendingCents()).isEqualTo(3100);
    }

    @Test
    void aSettledChargeIsNeverOverwritten() {
        GuestCharge opened = repository.insert(opened(250, AT));
        GuestCharge captured = opened.settled(true, AT);
        repository.update(captured);

        assertThat(repository.update(opened.failed("tarde de mais", AT, POLICY))).isFalse();
        assertThat(repository.findByTripId(opened.tripId())).contains(captured);
    }

    @Test
    void aFailedChargeIsDueAfterTheDelayAndOnlyOneClaimWins() {
        GuestCharge failed = repository.insert(opened(250, AT)).failed("gateway em baixo", AT, POLICY);
        repository.update(failed);
        Instant due = AT.plus(POLICY.retryDelay());

        assertThat(repository.findDueForRetry(due.minusSeconds(1), 3)).doesNotContain(failed.tripId());
        assertThat(repository.findDueForRetry(due, 3)).contains(failed.tripId());
        assertThat(repository.findDueForRetry(due, 1)).doesNotContain(failed.tripId());

        assertThat(repository.claim(failed.tripId(), due, due.plus(POLICY.retryDelay()))).isTrue();
        assertThat(repository.claim(failed.tripId(), due, due.plus(POLICY.retryDelay()))).isFalse();
        assertThat(repository.findByTripId(failed.tripId()).orElseThrow().lastError()).isEqualTo("gateway em baixo");
    }

    @Test
    void theGuestsChargesComeNewestFirst() {
        GuestCharge older = repository.insert(opened(250, AT));
        GuestCharge newer = repository.insert(opened(5600, AT.plus(1, ChronoUnit.HOURS)));

        assertThat(repository.findByGuest(guest)).containsExactly(newer, older);
    }

    @Test
    void aSecondChargeForTheSameTripIsRefused() {
        GuestCharge first = repository.insert(opened(250, AT));
        GuestCharge again = GuestCharge.open(first.tripId(), guest, "x", DepositSettlement.of(255, 2500), AT, POLICY);

        assertThatThrownBy(() -> repository.insert(again)).isInstanceOf(ChargeAlreadyRecorded.class);
        assertThat(repository.findByTripId(first.tripId())).contains(first);
    }

    @Test
    void theDatabaseRefusesACaptureAboveTheDeposit() {
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO payment_charge (trip_id, guest_id, charge_cents, deposit_cents, captured_cents,
                    released_cents, extra_cents, status, created_at, next_attempt_at)
                VALUES (?, ?, 5600, 2500, 5600, -3100, 0, 'SETTLING', now(), now())""", UUID.randomUUID(), guest))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void theDatabaseRefusesAFinalStatusWithoutTheSettlementDate() {
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO payment_charge (trip_id, guest_id, charge_cents, deposit_cents, captured_cents,
                    released_cents, extra_cents, status, created_at, next_attempt_at)
                VALUES (?, ?, 250, 2500, 250, 2250, 0, 'CAPTURED', now(), now())""", UUID.randomUUID(), guest))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(ChargeStatus.CAPTURED.isFinal()).isTrue();
    }
}
