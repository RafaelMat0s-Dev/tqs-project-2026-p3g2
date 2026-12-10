package pt.marazul.payment.api;

import java.util.UUID;

public record TripSettlementRequest(UUID tripId, String guestId, String authorizationId, long depositCents,
                                    long chargeCents) {
}
