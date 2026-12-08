package pt.marazul.booking.application;

public class DepositRefused extends RuntimeException {
    public DepositRefused(String message) {
        super(message);
    }
}
