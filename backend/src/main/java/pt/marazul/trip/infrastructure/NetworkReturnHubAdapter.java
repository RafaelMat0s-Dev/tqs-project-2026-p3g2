package pt.marazul.trip.infrastructure;

import org.springframework.stereotype.Component;
import pt.marazul.network.api.NetworkApi;
import pt.marazul.trip.application.ReturnHubPort;

import java.util.Optional;

@Component
class NetworkReturnHubAdapter implements ReturnHubPort {
    private final NetworkApi network;

    NetworkReturnHubAdapter(NetworkApi network) {
        this.network = network;
    }

    @Override
    public Optional<ReturnHub> lockForReturn(String hubCode) {
        return network.lockForReturn(hubCode)
                .map(hub -> new ReturnHub(hub.code(), hub.name(), hub.acceptsReturns(), hub.freeDocks()));
    }

    @Override
    public Optional<AlternativeHub> nearestWithFreeDocks(String hubCode, long radiusMeters) {
        return network.nearestHubWithFreeDocks(hubCode, radiusMeters)
                .map(hub -> new AlternativeHub(hub.code(), hub.name(), hub.distanceMeters()));
    }
}
