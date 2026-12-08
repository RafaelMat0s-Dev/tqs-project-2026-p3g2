package pt.marazul.booking.domain;

public class ReservationStartNotInFuture extends RuntimeException {
    public ReservationStartNotInFuture() {
        super("A hora de início tem de ser no futuro.");
    }
}
