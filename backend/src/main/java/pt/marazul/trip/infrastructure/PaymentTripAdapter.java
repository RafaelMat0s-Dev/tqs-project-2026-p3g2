package pt.marazul.trip.infrastructure;

import org.springframework.stereotype.Component;
import pt.marazul.payment.api.PaymentFacade;
import pt.marazul.payment.api.TripChargeView;
import pt.marazul.trip.application.TripPaymentPort;
import pt.marazul.trip.application.TripSettlement;

import java.util.Optional;
import java.util.UUID;

@Component
class PaymentTripAdapter implements TripPaymentPort {
    private final PaymentFacade payments;

    PaymentTripAdapter(PaymentFacade payments) {
        this.payments = payments;
    }

    @Override
    public Optional<TripSettlement> settlementOf(UUID tripId) {
        return payments.chargeForTrip(tripId).map(PaymentTripAdapter::settlement);
    }

    private static TripSettlement settlement(TripChargeView charge) {
        return new TripSettlement(charge.depositCents(), charge.capturedCents(), charge.releasedCents(),
                charge.extraCents(), TripSettlement.Status.valueOf(charge.status().name()), charge.retrying());
    }
}
