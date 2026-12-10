package pt.marazul.payment.infrastructure;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;
import pt.marazul.payment.application.ChargeAlreadyRecorded;
import pt.marazul.payment.application.ChargeRepository;
import pt.marazul.payment.domain.GuestCharge;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class JpaChargeRepository implements ChargeRepository {
    private final PaymentChargeJpaRepository jpa;

    public JpaChargeRepository(PaymentChargeJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public Optional<GuestCharge> findByTripId(UUID tripId) {
        return jpa.findById(tripId).map(PaymentChargeEntity::toDomain);
    }

    @Override
    public List<GuestCharge> findByGuest(String guestId) {
        return jpa.findByGuestIdOrderBySettledAtDesc(guestId).stream().map(PaymentChargeEntity::toDomain).toList();
    }

    @Override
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
}
