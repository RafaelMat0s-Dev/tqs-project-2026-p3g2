package pt.marazul.payment.api;

import org.junit.jupiter.api.Test;
import pt.marazul.payment.application.InMemoryChargeRepository;
import pt.marazul.payment.application.TripSettlementService;
import pt.marazul.payment.domain.SettlementPolicy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import pt.marazul.payment.infrastructure.SimulatedPaymentGateway;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PaymentFacadeTest {
    private final SimulatedPaymentGateway gateway = new SimulatedPaymentGateway();
    private final PaymentFacade facade = new PaymentFacade(gateway, new TripSettlementService(gateway,
            new InMemoryChargeRepository(), new SettlementPolicy(3, Duration.ofMinutes(2)),
            Clock.fixed(Instant.parse("2026-12-07T19:00:00Z"), ZoneOffset.UTC)));

    @Test
    void preAuthorizingWithAValidTokenReturnsTheAuthorizationId() {
        assertThat(facade.preAuthorizeDeposit("guest-1", 2500, "tok_visa")).startsWith("sim_");
    }

    @Test
    void preAuthorizingWithTheDeclinedTokenThrowsDepositDeclined() {
        assertThatThrownBy(() -> facade.preAuthorizeDeposit("guest-1", 2500, "tok_chargeDeclined"))
                .isInstanceOf(DepositDeclined.class);
    }

    @Test
    void releasingTheDepositTwiceDoesNotThrow() {
        String id = facade.preAuthorizeDeposit("guest-1", 2500, "tok_visa");
        facade.releaseDeposit(id);
        assertThatCode(() -> facade.releaseDeposit(id)).doesNotThrowAnyException();
    }

    @Test
    void settlingATripReturnsTheChargeAndItIsListedForTheGuest() {
        UUID tripId = UUID.randomUUID();
        String id = facade.preAuthorizeDeposit("duarte", 2500, "tok_chargeCustomerFail");

        TripChargeView charge = facade.settleTrip(new TripSettlementRequest(tripId, "duarte", id, 2500, 5600));

        Instant at = Instant.parse("2026-12-07T19:00:00Z");
        assertThat(charge).isEqualTo(new TripChargeView(tripId, at, at, 5600, 2500, 2500, 0, 3100,
                TripChargeView.Status.PENDING, 3100, 1, false));
        assertThat(facade.chargeForTrip(tripId)).contains(charge);
        assertThat(facade.chargesOf("duarte")).isEqualTo(new GuestChargesView(List.of(charge), 3100));
        assertThat(facade.chargesOf("marta")).isEqualTo(new GuestChargesView(List.of(), 0));
    }
}
