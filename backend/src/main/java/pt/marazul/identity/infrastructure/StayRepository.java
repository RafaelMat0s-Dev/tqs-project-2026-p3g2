package pt.marazul.identity.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

interface StayRepository extends JpaRepository<StayEntity, UUID> {
    Optional<StayEntity> findByExternalRef(String externalRef);
}
