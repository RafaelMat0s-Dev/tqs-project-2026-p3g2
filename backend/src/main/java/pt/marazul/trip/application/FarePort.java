package pt.marazul.trip.application;

import pt.marazul.trip.domain.Fare;

@FunctionalInterface
public interface FarePort {
    Fare forContractVersion(int contractVersion);
}
