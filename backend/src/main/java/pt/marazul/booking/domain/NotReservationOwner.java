package pt.marazul.booking.domain;

public class NotReservationOwner extends RuntimeException {
    public NotReservationOwner() {
        super("Esta reserva pertence a outro hóspede.");
    }
}
