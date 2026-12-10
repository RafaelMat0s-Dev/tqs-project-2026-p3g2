package pt.marazul.payment.application;

import java.util.UUID;

public record SettleTrip(UUID tripId, String guestId, String authorizationId, long depositCents, long chargeCents) {
}
