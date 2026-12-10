package pt.marazul.payment.application;

import pt.marazul.payment.domain.GuestCharge;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ChargeRepository {
    Optional<GuestCharge> findByTripId(UUID tripId);

    List<GuestCharge> findByGuest(String guestId);

    GuestCharge insert(GuestCharge charge);
}
