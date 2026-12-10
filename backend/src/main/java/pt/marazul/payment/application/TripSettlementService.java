package pt.marazul.payment.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import pt.marazul.payment.domain.DepositSettlement;
import pt.marazul.payment.domain.GuestCharge;
import pt.marazul.payment.domain.SettlementPolicy;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class TripSettlementService {
    private static final Logger log = LoggerFactory.getLogger(TripSettlementService.class);

    private final PaymentGateway gateway;
    private final ChargeRepository charges;
    private final SettlementPolicy policy;
    private final Clock clock;

    public TripSettlementService(PaymentGateway gateway, ChargeRepository charges, SettlementPolicy policy, Clock clock) {
        this.gateway = gateway;
        this.charges = charges;
        this.policy = policy;
        this.clock = clock;
    }

    public SettlementPolicy policy() {
        return policy;
    }

    public GuestCharge settle(SettleTrip trip) {
        Optional<GuestCharge> existing = charges.findByTripId(trip.tripId());
        if (existing.isPresent()) {
            return existing.get();
        }
        GuestCharge opened = GuestCharge.open(trip.tripId(), trip.guestId(), trip.authorizationId(),
                DepositSettlement.of(trip.chargeCents(), trip.depositCents()), now(), policy);
        try {
            charges.insert(opened);
        } catch (ChargeAlreadyRecorded recorded) {
            return charges.findByTripId(trip.tripId()).orElseThrow(() -> recorded);
        }
        return attempt(opened);
    }

    public int retryDue() {
        Instant now = now();
        int retried = 0;
        for (UUID tripId : charges.findDueForRetry(now, policy.maxAttempts())) {
            if (charges.claim(tripId, now, now.plus(policy.retryDelay()))) {
                charges.findByTripId(tripId).filter(charge -> charge.retrying(policy)).ifPresent(this::attempt);
                retried++;
            }
        }
        return retried;
    }

    private GuestCharge attempt(GuestCharge charge) {
        GuestCharge outcome;
        try {
            outcome = charge.settled(applyAtGateway(charge), now());
        } catch (RuntimeException failure) {
            outcome = charge.failed(failure.getClass().getSimpleName() + ": " + failure.getMessage(), now(), policy);
            log.atWarn().addKeyValue("tripId", charge.tripId()).addKeyValue("attempt", outcome.attempts())
                    .addKeyValue("retrying", outcome.retrying(policy)).setCause(failure)
                    .log("A liquidação do encargo falhou");
        }
        if (!charges.update(outcome)) {
            return charges.findByTripId(charge.tripId()).orElse(outcome);
        }
        log.atInfo().addKeyValue("tripId", charge.tripId()).addKeyValue("status", outcome.status())
                .addKeyValue("capturedCents", outcome.settlement().capturedCents())
                .addKeyValue("extraCents", outcome.settlement().extraCents()).log("Liquidação do encargo registada");
        return outcome;
    }

    private boolean applyAtGateway(GuestCharge charge) {
        DepositSettlement settlement = charge.settlement();
        String key = charge.tripId().toString();
        if (settlement.capturedCents() > 0) {
            gateway.captureAndReleaseRest(charge.authorizationId(), settlement.capturedCents(), key + ":capture");
        } else {
            gateway.release(charge.authorizationId());
        }
        if (settlement.extraCents() == 0) {
            return true;
        }
        try {
            gateway.chargeApart(charge.guestId(), charge.authorizationId(), settlement.extraCents(), key + ":charge");
            return true;
        } catch (PaymentDeclined declined) {
            log.atWarn().addKeyValue("tripId", charge.tripId()).addKeyValue("pendingCents", settlement.extraCents())
                    .log("Cobrança à parte recusada; o valor fica pendente");
            return false;
        }
    }

    public Optional<GuestCharge> forTrip(UUID tripId) {
        return charges.findByTripId(tripId);
    }

    public List<GuestCharge> ofGuest(String guestId) {
        return charges.findByGuest(guestId);
    }

    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }
}
