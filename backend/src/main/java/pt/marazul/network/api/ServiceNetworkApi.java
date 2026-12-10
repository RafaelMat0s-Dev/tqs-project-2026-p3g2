package pt.marazul.network.api;

import org.springframework.stereotype.Component;
import pt.marazul.network.application.LocationService;
import pt.marazul.network.application.SegmentNotFound;
import pt.marazul.network.application.SegmentService;
import pt.marazul.network.domain.Segment;

import java.util.Optional;

@Component
public class ServiceNetworkApi implements NetworkApi {
    private final SegmentService segments;
    private final LocationService locations;

    public ServiceNetworkApi(SegmentService segments, LocationService locations) {
        this.segments = segments;
        this.locations = locations;
    }

    @Override
    public Optional<Integer> consumptionTenthsPp(String fromCode, String toCode) {
        try {
            Segment segment = segments.find(fromCode, toCode);
            return Optional.of(segments.consumptionPp(segment).movePointRight(1).intValueExact());
        } catch (SegmentNotFound notFound) {
            return Optional.empty();
        }
    }

    @Override
    public Optional<Integer> distanceMeters(String fromCode, String toCode) {
        try {
            return Optional.of(segments.find(fromCode, toCode).distanceMeters());
        } catch (SegmentNotFound notFound) {
            return Optional.empty();
        }
    }

    @Override
    public Optional<NetworkLocation> location(String code) {
        return locations.find(code)
                .map(location -> new NetworkLocation(location.code(), location.name(), location.acceptsReturns()));
    }

    @Override
    public Optional<HubOccupancy> lockForReturn(String code) {
        return locations.lockForReturn(code).map(availability -> new HubOccupancy(availability.location().code(),
                availability.location().name(), availability.acceptsReturns(),
                availability.freeDocks() == null ? 0 : availability.freeDocks()));
    }

    @Override
    public Optional<NearbyHub> nearestHubWithFreeDocks(String code, long radiusMeters) {
        return locations.nearestWithFreeDocks(code, radiusMeters).map(alternative -> new NearbyHub(
                alternative.hub().code(), alternative.hub().name(), alternative.distanceMeters()));
    }
}
