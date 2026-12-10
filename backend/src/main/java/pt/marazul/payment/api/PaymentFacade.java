package pt.marazul.payment.api;

import org.springframework.stereotype.Component;
import pt.marazul.payment.application.PaymentDeclined;
import pt.marazul.payment.application.PaymentGateway;
import pt.marazul.payment.application.SettleTrip;
import pt.marazul.payment.application.TripSettlementService;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
public class PaymentFacade {
    private final PaymentGateway gateway;
    private final TripSettlementService settlements;

    public PaymentFacade(PaymentGateway gateway, TripSettlementService settlements) {
        this.gateway = gateway;
        this.settlements = settlements;
    }

    public String preAuthorizeDeposit(String guestId, long amountCents, String paymentMethod) {
        try {
            return gateway.preAuthorize(guestId, amountCents, paymentMethod);
        } catch (PaymentDeclined e) {
            throw new DepositDeclined(e.getMessage());
        }
    }

    public void releaseDeposit(String authorizationId) {
        gateway.release(authorizationId);
    }

    public TripChargeView settleTrip(TripSettlementRequest request) {
        return TripChargeView.from(settlements.settle(new SettleTrip(request.tripId(), request.guestId(),
                request.authorizationId(), request.depositCents(), request.chargeCents())), settlements.policy());
    }

    public Optional<TripChargeView> chargeForTrip(UUID tripId) {
        return settlements.forTrip(tripId).map(charge -> TripChargeView.from(charge, settlements.policy()));
    }

    public GuestChargesView chargesOf(String guestId) {
        List<TripChargeView> charges = settlements.ofGuest(guestId).stream()
                .map(charge -> TripChargeView.from(charge, settlements.policy())).toList();
        return new GuestChargesView(charges, charges.stream().mapToLong(TripChargeView::pendingCents).sum());
    }
}
