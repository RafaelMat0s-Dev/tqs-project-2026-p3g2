package pt.marazul.network.domain;

import java.util.Comparator;
import java.util.Map;
import java.util.Optional;

/** Proposta de hub alternativo quando o hub escolhido não tem docas livres (BR12). */
public final class AlternativeHubs {
    private AlternativeHubs() {
    }

    public record AlternativeHub(Location hub, long distanceMeters) { }

    /**
     * O hub mais próximo de {@code full} com pelo menos uma doca livre, a uma distância até {@code radiusMeters}
     * (inclusive). Empates de distância decidem-se pelo código, para o resultado ser sempre o mesmo.
     */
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
