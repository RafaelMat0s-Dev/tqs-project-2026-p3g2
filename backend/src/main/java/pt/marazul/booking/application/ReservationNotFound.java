package pt.marazul.booking.application;

public class ReservationNotFound extends RuntimeException {
    public ReservationNotFound() {
        super("Reserva não encontrada.");
    }
}
