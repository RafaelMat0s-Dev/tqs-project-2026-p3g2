package pt.marazul.trip.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import pt.marazul.trip.domain.ReturnWarning;
import pt.marazul.trip.domain.Trip;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

@Service
public class ReturnWarningService {
    private static final Logger log = LoggerFactory.getLogger(ReturnWarningService.class);
    private static final String RULE = "BR4";

    private final TripRepository trips;
    private final AutonomyPort autonomy;
    private final ReturnWarningMetrics metrics;
    private final Clock clock;

    public ReturnWarningService(TripRepository trips, AutonomyPort autonomy, ReturnWarningMetrics metrics, Clock clock) {
        this.trips = trips;
        this.autonomy = autonomy;
        this.metrics = metrics;
        this.clock = clock;
    }

    public void onReading(String vehicleCode, int batteryPercentage, boolean locked, Instant originAt) {
        if (locked) {
            return;
        }
        trips.findLatestOfVehicle(vehicleCode)
                .filter(Trip::awaitsReturnWarning)
                .filter(trip -> autonomy.isBreached(trip.returnRequiredPercentage(), batteryPercentage))
                .ifPresent(trip -> warn(trip, batteryPercentage, originAt));
    }

    private void warn(Trip trip, int batteryPercentage, Instant originAt) {
        Instant issuedAt = clock.instant();
        if (!trips.recordReturnWarning(trip.id(), new ReturnWarning(issuedAt, batteryPercentage))) {
            return;
        }
        metrics.warningIssued(latency(originAt, issuedAt));
        log.atInfo()
                .addKeyValue("tripId", trip.id())
                .addKeyValue("vehicleId", trip.vehicleId())
                .addKeyValue("rule", RULE)
                .log("Aviso de carga emitido");
    }

    private static Duration latency(Instant originAt, Instant issuedAt) {
        Duration latency = Duration.between(originAt, issuedAt);
        return latency.isNegative() ? Duration.ZERO : latency;
    }
}
