package pt.marazul.trip.infrastructure;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface TripJpaRepository extends JpaRepository<TripEntity, UUID> {
    @Query("""
            SELECT t FROM TripEntity t
            WHERE t.vehicleCode = :vehicleCode AND t.returnRequiredPercentage IS NOT NULL AND t.returnWarningAt IS NULL
            ORDER BY t.startedAt DESC""")
    List<TripEntity> findAwaitingReturnWarning(@Param("vehicleCode") String vehicleCode, Pageable page);

    @Modifying
    @Query("""
            UPDATE TripEntity t SET t.returnWarningAt = :issuedAt, t.returnWarningBattery = :battery
            WHERE t.id = :id AND t.returnWarningAt IS NULL""")
    int recordReturnWarning(@Param("id") UUID id, @Param("issuedAt") Instant issuedAt, @Param("battery") int battery);
}
