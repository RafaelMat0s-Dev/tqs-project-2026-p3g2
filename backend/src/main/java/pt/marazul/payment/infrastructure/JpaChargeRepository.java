package pt.marazul.payment.infrastructure;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import pt.marazul.payment.application.ChargeAlreadyRecorded;
import pt.marazul.payment.application.ChargeRepository;
import pt.marazul.payment.domain.ChargeStatus;
import pt.marazul.payment.domain.GuestCharge;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Repository
public class JpaChargeRepository implements ChargeRepository {
    private static final Set<ChargeStatus> OPEN = Set.of(ChargeStatus.SETTLING, ChargeStatus.FAILED);
    private static final int RETRY_BATCH = 50;

    private final PaymentChargeJpaRepository jpa;

    public JpaChargeRepository(PaymentChargeJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public Optional<GuestCharge> findByTripId(UUID tripId) {
        return jpa.findById(tripId).map(PaymentChargeEntity::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public List<GuestCharge> findByGuest(String guestId) {
        return jpa.findByGuestIdOrderByCreatedAtDesc(guestId).stream().map(PaymentChargeEntity::toDomain).toList();
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public GuestCharge insert(GuestCharge charge) {
        if (jpa.existsById(charge.tripId())) {
            throw new ChargeAlreadyRecorded(charge.tripId());
        }
        try {
            return jpa.saveAndFlush(new PaymentChargeEntity(charge)).toDomain();
        } catch (DataIntegrityViolationException duplicate) {
            throw new ChargeAlreadyRecorded(charge.tripId());
        }
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean update(GuestCharge charge) {
        return jpa.updateOpen(charge.tripId(), OPEN, charge.status(), charge.attempts(), charge.lastError(),
                charge.nextAttemptAt(), charge.settledAt()) == 1;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public List<UUID> findDueForRetry(Instant now, int maxAttempts) {
        return jpa.findDueForRetry(OPEN, maxAttempts, now, Limit.of(RETRY_BATCH));
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean claim(UUID tripId, Instant now, Instant leaseUntil) {
        return jpa.claim(tripId, OPEN, now, leaseUntil) == 1;
    }
}
