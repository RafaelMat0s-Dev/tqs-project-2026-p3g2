package pt.marazul.payment.application;

import pt.marazul.payment.domain.GuestCharge;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class InMemoryChargeRepository implements ChargeRepository {
    private final Map<UUID, GuestCharge> charges = new ConcurrentHashMap<>();

    @Override
    public Optional<GuestCharge> findByTripId(UUID tripId) {
        return Optional.ofNullable(charges.get(tripId));
    }

    @Override
    public List<GuestCharge> findByGuest(String guestId) {
        return charges.values().stream().filter(charge -> charge.guestId().equals(guestId))
                .sorted(Comparator.comparing(GuestCharge::settledAt).reversed()).toList();
    }

    @Override
    public GuestCharge insert(GuestCharge charge) {
        if (charges.putIfAbsent(charge.tripId(), charge) != null) {
            throw new ChargeAlreadyRecorded(charge.tripId());
        }
        return charge;
    }
}
