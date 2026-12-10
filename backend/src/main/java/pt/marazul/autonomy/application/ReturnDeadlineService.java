package pt.marazul.autonomy.application;

import pt.marazul.autonomy.domain.ReturnDeadline;

import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Optional;

public class ReturnDeadlineService {
    private final DestinationPort destinations;
    private final DistancePort distances;

    public ReturnDeadlineService(DestinationPort destinations, DistancePort distances) {
        this.destinations = destinations;
        this.distances = distances;
    }

    /** BR5: só para pontos de interesse com troço de ida e de regresso; um hub ou um percurso desconhecido não é recusado. */
    public void requireReturnBeforeDeadline(String originHubCode, String destinationCode, Instant unlockAt,
                                            LocalTime deadline, int speedKmh, ZoneId zone) {
        if (!isPointOfInterest(destinationCode)) {
            return;
        }
        Optional<Integer> outbound = distances.distanceMeters(originHubCode, destinationCode);
        Optional<Integer> back = distances.distanceMeters(destinationCode, originHubCode);
        if (outbound.isEmpty() || back.isEmpty()) {
            return;
        }
        int minutes = ReturnDeadline.roundTripMinutes(outbound.get(), back.get(), speedKmh);
        ReturnDeadline.checkUnlock(unlockAt, minutes, deadline, zone);
    }

    private boolean isPointOfInterest(String code) {
        return destinations.find(code).map(found -> !found.hasHub()).orElse(false);
    }
}
