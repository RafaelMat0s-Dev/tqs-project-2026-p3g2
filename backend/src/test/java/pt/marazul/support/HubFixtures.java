package pt.marazul.support;

import org.springframework.context.ApplicationEventPublisher;
import pt.marazul.fleet.api.FleetApi;
import pt.marazul.fleet.api.VehicleView;
import pt.marazul.telemetry.api.TelemetryReadingReceived;

import java.text.Normalizer;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public final class HubFixtures {
    private static final Instant READING_AT = Instant.parse("2026-11-20T14:31:07Z");

    private HubFixtures() {
    }

    public static String uniqueHub(String name) {
        String slug = Normalizer.normalize(name, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT).strip().replaceAll("[^a-z0-9]+", "-");
        return slug + "-" + UUID.randomUUID().toString().substring(0, 8);
    }

    public static VehicleView availableBike(FleetApi fleet, ApplicationEventPublisher events, String hub, String type,
                                            int battery) {
        VehicleView bike = registerActive(fleet, hub, type);
        events.publishEvent(new TelemetryReadingReceived(bike.code(), READING_AT, battery, true, hub, false));
        return fleet.findById(bike.id()).orElseThrow();
    }

    public static VehicleView registerActive(FleetApi fleet, String hub, String type) {
        for (int attempt = 0; attempt < 200; attempt++) {
            String code = "B-" + ThreadLocalRandom.current().nextInt(100, 1000);
            if (fleet.findByCode(code).isEmpty()) {
                return fleet.activate(fleet.register(code, type, hub).id());
            }
        }
        throw new IllegalStateException("sem código B-xx livre");
    }
}
