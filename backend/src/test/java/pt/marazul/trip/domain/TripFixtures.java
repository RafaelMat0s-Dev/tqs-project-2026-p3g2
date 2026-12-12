package pt.marazul.trip.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public final class TripFixtures {
    public static final Instant STARTED_AT = Instant.parse("2026-12-01T15:02:00Z");
    public static final String HUB = "hotel-alvina-mar";
    public static final String VIEWPOINT = "miradouro-costa-norte";

    private TripFixtures() { }

    public static Trip toViewpoint(String vehicleCode, String guestId) {
        return new Trip(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), vehicleCode, guestId, STARTED_AT,
                HUB, VIEWPOINT, new BigDecimal("24.3"), null);
    }

    public static Trip tripStartedAt(Instant startedAt) {
        return new Trip(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), "B-17", "marta", startedAt,
                HUB, null, null, null);
    }

    public static Trip withoutDestination(String vehicleCode, String guestId) {
        return new Trip(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), vehicleCode, guestId, STARTED_AT,
                HUB, null, null, null);
    }
}
