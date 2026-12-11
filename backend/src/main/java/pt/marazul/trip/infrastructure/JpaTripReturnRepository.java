package pt.marazul.trip.infrastructure;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;
import pt.marazul.shared.domain.BusinessRuleConflict;
import pt.marazul.trip.application.ReturnService;
import pt.marazul.trip.application.TripReturnRepository;
import pt.marazul.trip.domain.TripReturn;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Repository
public class JpaTripReturnRepository implements TripReturnRepository {
    private final TripReturnJpaRepository jpa;

    public JpaTripReturnRepository(TripReturnJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public boolean existsFor(UUID tripId) {
        return jpa.existsById(tripId);
    }

    @Override
    public Optional<TripReturn> findByTripId(UUID tripId) {
        return jpa.findById(tripId).map(TripReturnEntity::toDomain);
    }

    @Override
    public Map<UUID, TripReturn> findByTripIds(Collection<UUID> tripIds) {
        if (tripIds.isEmpty()) {
            return Map.of();
        }
        return jpa.findAllById(tripIds).stream()
                .map(TripReturnEntity::toDomain)
                .collect(Collectors.toMap(TripReturn::tripId, Function.identity()));
    }

    @Override
    public void save(TripReturn tripReturn) {
        if (jpa.existsById(tripReturn.tripId())) {
            throw new BusinessRuleConflict(ReturnService.TRIP_ALREADY_RETURNED, "Esta viagem já foi devolvida.");
        }
        try {
            jpa.saveAndFlush(new TripReturnEntity(tripReturn));
        } catch (DataIntegrityViolationException duplicate) {
            throw new BusinessRuleConflict(ReturnService.TRIP_ALREADY_RETURNED, "Esta viagem já foi devolvida.");
        }
    }
}
