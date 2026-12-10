package pt.marazul.maintenance.application;

import pt.marazul.maintenance.domain.Technician;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TechnicianDirectory {
    List<Technician> active();

    Optional<Technician> findActive(UUID id);

    Optional<Technician> findActiveByEmail(String email);
}
