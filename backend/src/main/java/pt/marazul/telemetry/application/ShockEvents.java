package pt.marazul.telemetry.application;

import pt.marazul.telemetry.domain.Alert;

public interface ShockEvents {
    void shockDetected(Alert alert);
}
