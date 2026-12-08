package pt.marazul.payment.application;

public class PaymentDeclined extends RuntimeException {
    public PaymentDeclined(String message) {
        super(message);
    }
}
