package pt.marazul.payment.application;

import pt.marazul.payment.domain.GuestCharge;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ChargeRepository {
    Optional<GuestCharge> findByTripId(UUID tripId);

    List<GuestCharge> findByGuest(String guestId);

    GuestCharge insert(GuestCharge charge);

    boolean update(GuestCharge charge);

    List<UUID> findDueForRetry(Instant now, int maxAttempts);

    boolean claim(UUID tripId, Instant now, Instant leaseUntil);
}
