package pt.marazul.trip.infrastructure;

import org.springframework.stereotype.Component;
import pt.marazul.network.api.NetworkApi;
import pt.marazul.trip.application.DestinationPort;

@Component
class NetworkDestinationAdapter implements DestinationPort {
    private final NetworkApi network;

    NetworkDestinationAdapter(NetworkApi network) {
        this.network = network;
    }

    @Override
    public boolean exists(String code) {
        return network.location(code).isPresent();
    }
}
