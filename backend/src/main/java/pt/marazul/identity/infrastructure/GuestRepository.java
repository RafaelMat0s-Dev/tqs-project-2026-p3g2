package pt.marazul.identity.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface GuestRepository extends JpaRepository<GuestEntity, UUID> {
    Optional<GuestEntity> findByCodeHashAndRemovedAtIsNull(String codeHash);

    boolean existsByCodeHash(String codeHash);

    List<GuestEntity> findByStayId(UUID stayId);
}
