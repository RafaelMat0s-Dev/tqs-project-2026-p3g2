package pt.marazul.trip.infrastructure;

import org.springframework.data.domain.Pageable;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TripJpaRepository extends JpaRepository<TripEntity, UUID> {
    List<TripEntity> findByGuestIdOrderByStartedAtDesc(String guestId);

    @Query("""
            SELECT t FROM TripEntity t
            WHERE t.vehicleCode = :vehicleCode
            ORDER BY t.startedAt DESC""")
    List<TripEntity> findLatestOfVehicle(@Param("vehicleCode") String vehicleCode, Pageable page);

    @Query("""
            SELECT t FROM TripEntity t
            WHERE NOT EXISTS (SELECT r FROM TripReturnEntity r WHERE r.tripId = t.id)
            ORDER BY t.startedAt ASC""")
    List<TripEntity> findInProgress();

    @Modifying
    @Query("""
            UPDATE TripEntity t SET t.returnWarningAt = :issuedAt, t.returnWarningBattery = :battery
            WHERE t.id = :id AND t.returnWarningAt IS NULL
            AND NOT EXISTS (SELECT r FROM TripReturnEntity r WHERE r.tripId = t.id)""")
    int recordReturnWarning(@Param("id") UUID id, @Param("issuedAt") Instant issuedAt, @Param("battery") int battery);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM TripEntity t WHERE t.id = :id")
    Optional<TripEntity> findForUpdate(@Param("id") UUID id);
}
