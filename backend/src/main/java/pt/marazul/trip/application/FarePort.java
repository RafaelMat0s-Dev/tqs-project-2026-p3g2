package pt.marazul.trip.application;

import pt.marazul.trip.domain.Fare;

/** O tarifário do contrato em vigor (BR10). */
@FunctionalInterface
public interface FarePort {
    Fare current();
}
