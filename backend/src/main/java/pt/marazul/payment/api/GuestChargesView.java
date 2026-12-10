package pt.marazul.payment.api;

import java.util.List;

public record GuestChargesView(List<TripChargeView> charges, long pendingCents) {
}
