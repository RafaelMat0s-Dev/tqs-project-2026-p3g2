package pt.marazul.payment.api;

public class DepositDeclined extends RuntimeException {
    public DepositDeclined(String message) {
        super(message);
    }
}
