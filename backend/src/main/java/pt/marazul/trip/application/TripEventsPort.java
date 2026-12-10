package pt.marazul.trip.application;

import pt.marazul.trip.domain.TripReturn;

public interface TripEventsPort {
    void tripEnded(ReturnableTripPort.ReturnableTrip trip, ReservationSnapshot reservation, TripReturn tripReturn);
}
