package pt.marazul.trip.application;

import pt.marazul.trip.domain.TripReturn;

/** Publica o evento ViagemTerminada. */
public interface TripEventsPort {
    void tripEnded(TripReturn tripReturn);
}
