package pt.marazul.autonomy.application;

import java.util.Optional;

public interface DestinationPort {
    Optional<Destination> find(String code);

    record Destination(String code, boolean hasHub) {
    }
}
