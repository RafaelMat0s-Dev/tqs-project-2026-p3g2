package pt.marazul.trip.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface TripReturnJpaRepository extends JpaRepository<TripReturnEntity, UUID> {
}
