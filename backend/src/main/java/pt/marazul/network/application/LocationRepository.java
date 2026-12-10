package pt.marazul.network.application;

import pt.marazul.network.domain.Location;

import java.util.List;
import java.util.Optional;

public interface LocationRepository {
    boolean exists(String code);

    Optional<Location> findByCode(String code);

    Optional<Location> lockByCode(String code);

    void save(Location location);

    void update(Location location);

    List<Location> findAll();
}
