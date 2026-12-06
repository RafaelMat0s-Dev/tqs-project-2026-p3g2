package pt.marazul.trip.infrastructure;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.Optional;
import java.util.UUID;

public interface TripJpaRepository extends JpaRepository<TripEntity, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<TripEntity> findFirstByVehicleCodeOrderByStartedAtDesc(String vehicleCode);
}
