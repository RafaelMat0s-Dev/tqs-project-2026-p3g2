package pt.marazul.payment.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface PaymentChargeJpaRepository extends JpaRepository<PaymentChargeEntity, UUID> {
    List<PaymentChargeEntity> findByGuestIdOrderBySettledAtDesc(String guestId);
}
