package pt.marazul.trip.infrastructure;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import pt.marazul.payment.api.PaymentFacade;
import pt.marazul.payment.api.TripSettlementRequest;
import pt.marazul.trip.api.TripEnded;

@Component
class TripSettlementListener {
    private static final Logger log = LoggerFactory.getLogger(TripSettlementListener.class);

    private final PaymentFacade payments;

    TripSettlementListener(PaymentFacade payments) {
        this.payments = payments;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    void settle(TripEnded event) {
        try {
            payments.settleTrip(new TripSettlementRequest(event.tripId(), event.guestId(),
                    event.paymentAuthorizationId(), event.depositCents(), event.chargeCents()));
        } catch (RuntimeException failure) {
            log.atError().addKeyValue("tripId", event.tripId()).setCause(failure)
                    .log("Não foi possível liquidar o encargo da viagem");
        }
    }
}
