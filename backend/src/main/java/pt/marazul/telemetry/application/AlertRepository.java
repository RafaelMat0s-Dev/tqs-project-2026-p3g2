package pt.marazul.telemetry.application;

import pt.marazul.telemetry.domain.Alert;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AlertRepository {
    Optional<Alert> openIfNone(Alert alert);

    Optional<Alert> findById(UUID id);

    List<Alert> findOpen();

    boolean acknowledge(UUID id, String by, Instant at);
}
