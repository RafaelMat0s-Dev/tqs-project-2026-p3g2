package pt.marazul.payment.application;

import pt.marazul.payment.domain.GuestCharge;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

public class InMemoryChargeRepository implements ChargeRepository {
    private final Map<UUID, GuestCharge> charges = new ConcurrentHashMap<>();
    private final AtomicInteger failingUpdates = new AtomicInteger();

    public void failNextUpdates(int count) {
        failingUpdates.set(count);
    }

    @Override
    public Optional<GuestCharge> findByTripId(UUID tripId) {
        return Optional.ofNullable(charges.get(tripId));
    }

    @Override
    public List<GuestCharge> findByGuest(String guestId) {
        return charges.values().stream().filter(charge -> charge.guestId().equals(guestId))
                .sorted(Comparator.comparing(GuestCharge::createdAt).reversed()).toList();
    }

    @Override
    public GuestCharge insert(GuestCharge charge) {
        if (charges.putIfAbsent(charge.tripId(), charge) != null) {
            throw new ChargeAlreadyRecorded(charge.tripId());
        }
        return charge;
    }

    @Override
    public synchronized boolean update(GuestCharge charge) {
        if (failingUpdates.getAndUpdate(n -> Math.max(0, n - 1)) > 0) {
            throw new IllegalStateException("base de dados indisponível");
        }
        GuestCharge current = charges.get(charge.tripId());
        if (current == null || current.status().isFinal()) {
            return false;
        }
        charges.put(charge.tripId(), charge);
        return true;
    }

    @Override
    public List<UUID> findDueForRetry(Instant now, int maxAttempts) {
        return charges.values().stream()
                .filter(charge -> !charge.status().isFinal() && charge.attempts() < maxAttempts
                        && !charge.nextAttemptAt().isAfter(now))
                .map(GuestCharge::tripId).toList();
    }

    @Override
    public synchronized boolean claim(UUID tripId, Instant now, Instant leaseUntil) {
        GuestCharge current = charges.get(tripId);
        if (current == null || current.status().isFinal() || current.nextAttemptAt().isAfter(now)) {
            return false;
        }
        charges.put(tripId, new GuestCharge(current.tripId(), current.guestId(), current.authorizationId(),
                current.settlement(), current.status(), current.attempts(), current.lastError(), current.createdAt(),
                leaseUntil, current.settledAt()));
        return true;
    }
}
