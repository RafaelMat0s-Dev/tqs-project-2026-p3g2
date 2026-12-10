package pt.marazul.payment.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import pt.marazul.payment.domain.DepositSettlement;
import pt.marazul.payment.domain.GuestCharge;

import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class TripSettlementService {
    private static final Logger log = LoggerFactory.getLogger(TripSettlementService.class);

    private final PaymentGateway gateway;
    private final ChargeRepository charges;
    private final Clock clock;

    public TripSettlementService(PaymentGateway gateway, ChargeRepository charges, Clock clock) {
        this.gateway = gateway;
        this.charges = charges;
        this.clock = clock;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public GuestCharge settle(SettleTrip trip) {
        Optional<GuestCharge> existing = charges.findByTripId(trip.tripId());
        if (existing.isPresent()) {
            return existing.get();
        }
        DepositSettlement settlement = DepositSettlement.of(trip.chargeCents(), trip.depositCents());
        if (settlement.capturedCents() > 0) {
            gateway.capture(trip.authorizationId(), settlement.capturedCents());
        } else {
            gateway.release(trip.authorizationId());
        }
        boolean extraCharged = settlement.extraCents() == 0 || chargeSeparately(trip, settlement.extraCents());
        GuestCharge charge = charges.insert(GuestCharge.settled(trip.tripId(), trip.guestId(), settlement, extraCharged,
                clock.instant().truncatedTo(ChronoUnit.MICROS)));
        log.atInfo().addKeyValue("tripId", trip.tripId()).addKeyValue("capturedCents", settlement.capturedCents())
                .addKeyValue("extraCents", settlement.extraCents()).addKeyValue("status", charge.status())
                .log("Encargo da viagem liquidado");
        return charge;
    }

    private boolean chargeSeparately(SettleTrip trip, long extraCents) {
        try {
            gateway.charge(trip.guestId(), trip.authorizationId(), extraCents);
            return true;
        } catch (PaymentDeclined declined) {
            log.atWarn().addKeyValue("tripId", trip.tripId()).addKeyValue("pendingCents", extraCents)
                    .log("Cobrança à parte recusada; o valor fica pendente");
            return false;
        } catch (RuntimeException failure) {
            log.atError().addKeyValue("tripId", trip.tripId()).addKeyValue("pendingCents", extraCents).setCause(failure)
                    .log("Cobrança à parte falhou; o valor fica pendente");
            return false;
        }
    }

    @Transactional(readOnly = true)
    public Optional<GuestCharge> forTrip(UUID tripId) {
        return charges.findByTripId(tripId);
    }

    @Transactional(readOnly = true)
    public List<GuestCharge> ofGuest(String guestId) {
        return charges.findByGuest(guestId);
    }
}
