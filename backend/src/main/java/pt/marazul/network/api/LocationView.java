package pt.marazul.network.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import pt.marazul.network.application.LocationAvailability;
import pt.marazul.network.domain.Location;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record LocationView(String code, String name, String kind, double latitude, double longitude, Integer docks,
                           Integer freeDocks, boolean acceptsReturns) {

    static LocationView of(Location location) {
        return new LocationView(location.code(), location.name(), location.kind().name(), location.latitude(),
                location.longitude(), location.docks(), null, location.acceptsReturns());
    }

    static LocationView of(LocationAvailability availability) {
        Location location = availability.location();
        return new LocationView(location.code(), location.name(), location.kind().name(), location.latitude(),
                location.longitude(), location.docks(), availability.freeDocks(), location.acceptsReturns());
    }
}
