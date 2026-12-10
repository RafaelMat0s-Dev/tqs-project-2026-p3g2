package pt.marazul.payment.application;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import pt.marazul.payment.domain.ChargeStatus;
import pt.marazul.payment.domain.GuestCharge;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class TripSettlementServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-07T19:00:00Z");
    private static final long DEPOSIT = 2500;
    private static final String AUTHORIZATION = "auth-duarte";

    private final FakeGateway gateway = new FakeGateway();
    private final InMemoryChargeRepository charges = new InMemoryChargeRepository();
    private final TripSettlementService service = new TripSettlementService(gateway, charges, Clock.fixed(NOW, ZoneOffset.UTC));
    private final UUID tripId = UUID.randomUUID();

    private SettleTrip trip(long chargeCents) {
        return new SettleTrip(tripId, "duarte", AUTHORIZATION, DEPOSIT, chargeCents);
    }

    @ParameterizedTest(name = "encargo {0}: captura {1} da caução")
    @CsvSource({"250, 250", "255, 255", "2500, 2500", "2501, 2500", "5600, 2500"})
    void theChargeIsCapturedFromTheDepositUpToItsAmount(long chargeCents, long captured) {
        service.settle(trip(chargeCents));

        assertThat(gateway.captured).containsExactly(Map.entry(AUTHORIZATION, captured));
        assertThat(gateway.released).isEmpty();
    }

    @Test
    void a250CentTripLeavesTheRestOfTheDepositReleased() {
        GuestCharge charge = service.settle(trip(250));

        assertThat(charge.settlement().releasedCents()).isEqualTo(2250);
        assertThat(charge.status()).isEqualTo(ChargeStatus.CAPTURED);
        assertThat(gateway.charged).isEmpty();
        assertThat(charge.settledAt()).isEqualTo(NOW);
    }

    @Test
    void aZeroChargeReleasesTheWholeDepositWithoutCapturing() {
        GuestCharge charge = service.settle(trip(0));

        assertThat(gateway.captured).isEmpty();
        assertThat(gateway.released).containsExactly(AUTHORIZATION);
        assertThat(charge.settlement().releasedCents()).isEqualTo(DEPOSIT);
    }

    @Test
    void the56EuroTripCaptures25AndCharges31Separately() {
        GuestCharge charge = service.settle(trip(5600));

        assertThat(gateway.captured).containsExactly(Map.entry(AUTHORIZATION, 2500L));
        assertThat(gateway.charged).containsExactly(Map.entry("duarte", 3100L));
        assertThat(charge.status()).isEqualTo(ChargeStatus.CHARGED);
        assertThat(charge.pendingCents()).isZero();
    }

    @Test
    void aDeclinedSeparateChargeLeavesThe31EurosPendingWithoutFailing() {
        gateway.declineCharges = true;

        GuestCharge charge = service.settle(trip(5600));

        assertThat(charge.status()).isEqualTo(ChargeStatus.PENDING);
        assertThat(charge.pendingCents()).isEqualTo(3100);
        assertThat(gateway.captured).containsExactly(Map.entry(AUTHORIZATION, 2500L));
        assertThat(charges.findByTripId(tripId)).contains(charge);
    }

    @Test
    void aGatewayFailureOnTheSeparateChargeKeepsTheCaptureRecordedAndTheRestPending() {
        gateway.chargesUnavailable = true;

        GuestCharge charge = service.settle(trip(5600));

        assertThat(charge.status()).isEqualTo(ChargeStatus.PENDING);
        assertThat(charge.pendingCents()).isEqualTo(3100);
        assertThat(charges.findByTripId(tripId)).contains(charge);
    }

    @Test
    void settlingTheSameTripTwiceNeverChargesTwice() {
        GuestCharge first = service.settle(trip(5600));
        int calls = gateway.calls();

        GuestCharge second = service.settle(trip(5600));

        assertThat(second).isEqualTo(first);
        assertThat(gateway.calls()).isEqualTo(calls);
        assertThat(charges.findByGuest("duarte")).hasSize(1);
    }

    @Test
    void theChargeIsRecordedForTheGuest() {
        GuestCharge charge = service.settle(trip(255));

        assertThat(service.forTrip(tripId)).contains(charge);
        assertThat(service.ofGuest("duarte")).containsExactly(charge);
        assertThat(service.ofGuest("marta")).isEmpty();
    }
}
