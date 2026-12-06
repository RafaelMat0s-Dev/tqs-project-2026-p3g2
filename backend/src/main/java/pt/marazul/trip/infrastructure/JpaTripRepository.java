package pt.marazul.trip.infrastructure;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import pt.marazul.trip.application.TripRepository;
import pt.marazul.trip.domain.ReturnWarning;
import pt.marazul.trip.domain.Trip;

import java.util.Optional;
import java.util.UUID;

@Repository
public class JpaTripRepository implements TripRepository {
    private static final PageRequest FIRST = PageRequest.of(0, 1);

    private final TripJpaRepository jpa;

    public JpaTripRepository(TripJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public Trip save(Trip trip) {
        return jpa.saveAndFlush(new TripEntity(trip)).toDomain();
    }

    @Override
    public Optional<Trip> findById(UUID id) {
        return jpa.findById(id).map(TripEntity::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Trip> findLatestAwaitingReturnWarning(String vehicleCode) {
        return jpa.findAwaitingReturnWarning(vehicleCode, FIRST).stream().findFirst().map(TripEntity::toDomain);
    }

    @Override
    @Transactional
    public boolean recordReturnWarning(UUID tripId, ReturnWarning warning) {
        return jpa.recordReturnWarning(tripId, warning.issuedAt(), warning.batteryPercentage()) == 1;
    }
}
