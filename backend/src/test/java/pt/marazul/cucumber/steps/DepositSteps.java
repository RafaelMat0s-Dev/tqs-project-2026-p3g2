package pt.marazul.cucumber.steps;

import io.cucumber.java.pt.Então;
import pt.marazul.support.RecordingPaymentGateway;

import static org.assertj.core.api.Assertions.assertThat;

public class DepositSteps {
    private final TripSteps trip;
    private final RecordingPaymentGateway payments;

    public DepositSteps(TripSteps trip, RecordingPaymentGateway payments) {
        this.trip = trip;
        this.payments = payments;
    }

    @Então("a caução da/do {word} é libertada")
    public void aCaucaoELibertada(String guest) {
        String authorization = trip.reservationOf(guest).paymentAuthorizationId();
        assertThat(authorization).as("autorização da caução").isNotNull();
        assertThat(payments.released()).contains(authorization);
    }
}
