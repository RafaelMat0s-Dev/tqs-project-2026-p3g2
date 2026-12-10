package pt.marazul.trip.application;

import java.util.Optional;

public interface ReturnHubPort {
    Optional<ReturnHub> lockForReturn(String hubCode);

    Optional<AlternativeHub> nearestWithFreeDocks(String hubCode, long radiusMeters);

    record ReturnHub(String code, String name, boolean acceptsReturns, int freeDocks) { }

    record AlternativeHub(String code, String name, long distanceMeters) { }
}
