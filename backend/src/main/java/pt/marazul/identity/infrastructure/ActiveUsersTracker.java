package pt.marazul.identity.infrastructure;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.MeterBinder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class ActiveUsersTracker implements MeterBinder {
    public enum Kind { GUEST, STAFF }

    private final Clock clock;
    private final Duration window;
    private final Map<Kind, Map<String, Instant>> lastSeen = new EnumMap<>(Kind.class);

    public ActiveUsersTracker(Clock clock,
                              @Value("${marazul.metrics.active-users-window:5m}") Duration window) {
        this.clock = clock;
        this.window = window;
        for (Kind kind : Kind.values()) {
            lastSeen.put(kind, new ConcurrentHashMap<>());
        }
    }

    public void seen(Kind kind, String id) {
        lastSeen.get(kind).put(id, clock.instant());
    }

    public long active(Kind kind) {
        Instant oldest = clock.instant().minus(window);
        Map<String, Instant> users = lastSeen.get(kind);
        users.values().removeIf(instant -> instant.isBefore(oldest));
        return users.size();
    }

    @Override
    public void bindTo(MeterRegistry registry) {
        for (Kind kind : Kind.values()) {
            Gauge.builder("marazul.users.active", this, tracker -> tracker.active(kind))
                    .tag("kind", kind.name().toLowerCase(Locale.ROOT))
                    .description("Utilizadores distintos com pedidos autenticados na janela recente")
                    .register(registry);
        }
    }
}
