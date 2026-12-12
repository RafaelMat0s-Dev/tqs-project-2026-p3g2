package pt.marazul.trip.application;

import pt.marazul.trip.domain.Trip;

import java.util.List;

public interface InProgressTripsPort {
    /** Viagens sem devolução, da mais antiga para a mais recente. */
    List<Trip> findInProgress();
}
