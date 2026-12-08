package pt.marazul.network.application;

import pt.marazul.network.domain.Location;

public record LocationAvailability(Location location, Integer freeDocks) {
    public boolean acceptsReturns() {
        return location.acceptsReturns();
    }
}
