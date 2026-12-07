package pt.marazul.trip.application;

import java.util.Optional;

/** Os hubs da rede vistos pela devolução (BR12). */
public interface ReturnHubPort {
    /** Bloqueia o local até ao fim da transação e só depois conta as docas livres. */
    Optional<ReturnHub> lockForReturn(String hubCode);

    Optional<AlternativeHub> nearestWithFreeDocks(String hubCode, long radiusMeters);

    record ReturnHub(String code, String name, boolean acceptsReturns, int freeDocks) { }

    record AlternativeHub(String code, String name, long distanceMeters) { }
}
