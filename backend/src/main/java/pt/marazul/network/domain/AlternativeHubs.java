package pt.marazul.network.domain;

import java.util.Comparator;
import java.util.Map;
import java.util.Optional;

public final class AlternativeHubs {
    private AlternativeHubs() {
    }

    public record AlternativeHub(Location hub, long distanceMeters) { }

    public static Optional<AlternativeHub> nearestWithFreeDocks(Location full, Map<Location, Integer> freeDocksByLocation,
                                                                long radiusMeters) {
        if (radiusMeters <= 0) {
            throw new IllegalArgumentException("O raio do hub alternativo tem de ser positivo.");
        }
        return freeDocksByLocation.entrySet().stream()
                .filter(entry -> entry.getKey().acceptsReturns())
                .filter(entry -> !entry.getKey().code().equals(full.code()))
                .filter(entry -> entry.getValue() != null && entry.getValue() > 0)
                .map(entry -> new AlternativeHub(entry.getKey(), full.distanceMetersTo(entry.getKey())))
                .filter(alternative -> alternative.distanceMeters() <= radiusMeters)
                .min(Comparator.comparingLong(AlternativeHub::distanceMeters)
                        .thenComparing(alternative -> alternative.hub().code()));
    }
}
