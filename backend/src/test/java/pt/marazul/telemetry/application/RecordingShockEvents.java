package pt.marazul.telemetry.application;

import pt.marazul.telemetry.domain.Alert;

import java.util.ArrayList;
import java.util.List;

/** Falso do porto que guarda os alertas publicados, só para testes. */
class RecordingShockEvents implements ShockEvents {
    final List<Alert> published = new ArrayList<>();

    @Override
    public void shockDetected(Alert alert) {
        published.add(alert);
    }
}
