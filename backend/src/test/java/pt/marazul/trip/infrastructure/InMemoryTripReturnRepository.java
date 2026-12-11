package pt.marazul.trip.infrastructure;

import pt.marazul.shared.domain.BusinessRuleConflict;
import pt.marazul.trip.application.ReturnService;
import pt.marazul.trip.application.TripReturnRepository;
import pt.marazul.trip.domain.TripReturn;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class InMemoryTripReturnRepository implements TripReturnRepository {
    private final Map<UUID, TripReturn> returns = new ConcurrentHashMap<>();

    @Override
    public boolean existsFor(UUID tripId) {
        return returns.containsKey(tripId);
    }

    @Override
    public Optional<TripReturn> findByTripId(UUID tripId) {
        return Optional.ofNullable(returns.get(tripId));
    }

    @Override
    public Map<UUID, TripReturn> findByTripIds(Collection<UUID> tripIds) {
        Map<UUID, TripReturn> found = new HashMap<>();
        for (UUID tripId : tripIds) {
            TripReturn tripReturn = returns.get(tripId);
            if (tripReturn != null) {
                found.put(tripId, tripReturn);
            }
        }
        return Map.copyOf(found);
    }

    @Override
    public void save(TripReturn tripReturn) {
        if (returns.putIfAbsent(tripReturn.tripId(), tripReturn) != null) {
            throw new BusinessRuleConflict(ReturnService.TRIP_ALREADY_RETURNED, "Esta viagem já foi devolvida.");
        }
    }
}
