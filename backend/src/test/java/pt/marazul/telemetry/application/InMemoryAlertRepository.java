package pt.marazul.telemetry.application;

import pt.marazul.telemetry.domain.Alert;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Falso em memória do porto, só para testes. */
class InMemoryAlertRepository implements AlertRepository {
    private final Map<UUID, Alert> alerts = new ConcurrentHashMap<>();

    @Override
    public synchronized Optional<Alert> openIfNone(Alert alert) {
        boolean alreadyOpen = alerts.values().stream()
                .anyMatch(a -> a.isOpen() && a.vehicleCode().equals(alert.vehicleCode()));
        if (alreadyOpen) {
            return Optional.empty();
        }
        alerts.put(alert.id(), alert);
        return Optional.of(alert);
    }

    @Override
    public Optional<Alert> findById(UUID id) {
        return Optional.ofNullable(alerts.get(id));
    }

    @Override
    public List<Alert> findOpen() {
        List<Alert> open = new ArrayList<>(alerts.values().stream().filter(Alert::isOpen).toList());
        open.sort(Comparator.comparing(Alert::detectedAt).reversed());
        return open;
    }

    @Override
    public synchronized boolean acknowledge(UUID id, String by, Instant at) {
        Alert alert = alerts.get(id);
        if (alert == null || !alert.isOpen()) {
            return false;
        }
        alerts.put(id, alert.acknowledge(by, at));
        return true;
    }

    /** Para os testes poderem semear alertas com instantes diferentes. */
    void add(Alert alert) {
        alerts.put(alert.id(), alert);
    }
}
