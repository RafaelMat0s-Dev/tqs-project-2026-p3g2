package pt.marazul.cucumber.steps;

import io.cucumber.java.pt.Então;
import pt.marazul.booking.application.ReservationRepository;
import pt.marazul.cucumber.GuestReservations;
import pt.marazul.support.RecordingPaymentGateway;

import static org.assertj.core.api.Assertions.assertThat;

public class DepositSteps {
    private final GuestReservations guestReservations;
    private final ReservationRepository reservations;
    private final RecordingPaymentGateway payments;

    public DepositSteps(GuestReservations guestReservations, ReservationRepository reservations,
                        RecordingPaymentGateway payments) {
        this.guestReservations = guestReservations;
        this.reservations = reservations;
        this.payments = payments;
    }

    @Então("a caução da/do {word} é libertada")
    public void aCaucaoELibertada(String guest) {
        String authorization = reservations.findById(guestReservations.of(guest)).orElseThrow().paymentAuthorizationId();
        assertThat(authorization).as("autorização da caução").isNotNull();
        assertThat(payments.released()).contains(authorization);
    }
}
