package pt.marazul.payment.infrastructure;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pt.marazul.payment.domain.ChargeStatus;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface PaymentChargeJpaRepository extends JpaRepository<PaymentChargeEntity, UUID> {
    List<PaymentChargeEntity> findByGuestIdOrderByCreatedAtDesc(String guestId);

    @Query("""
            SELECT c.tripId FROM PaymentChargeEntity c
            WHERE c.status IN :open AND c.attempts < :maxAttempts AND c.nextAttemptAt <= :now
            ORDER BY c.nextAttemptAt
            """)
    List<UUID> findDueForRetry(@Param("open") Collection<ChargeStatus> open, @Param("maxAttempts") int maxAttempts,
                               @Param("now") Instant now, Limit limit);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE PaymentChargeEntity c SET c.nextAttemptAt = :leaseUntil
            WHERE c.tripId = :tripId AND c.status IN :open AND c.nextAttemptAt <= :now
            """)
    int claim(@Param("tripId") UUID tripId, @Param("open") Collection<ChargeStatus> open, @Param("now") Instant now,
              @Param("leaseUntil") Instant leaseUntil);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE PaymentChargeEntity c SET c.status = :status, c.attempts = :attempts, c.lastError = :lastError,
                c.nextAttemptAt = :nextAttemptAt, c.settledAt = :settledAt
            WHERE c.tripId = :tripId AND c.status IN :open
            """)
    int updateOpen(@Param("tripId") UUID tripId, @Param("open") Collection<ChargeStatus> open,
                   @Param("status") ChargeStatus status, @Param("attempts") int attempts,
                   @Param("lastError") String lastError, @Param("nextAttemptAt") Instant nextAttemptAt,
                   @Param("settledAt") Instant settledAt);
}
