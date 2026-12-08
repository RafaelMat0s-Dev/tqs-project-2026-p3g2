package pt.marazul.payment.application;

public interface PaymentGateway {
    String preAuthorize(String customerRef, long amountCents, String paymentMethod);

    void release(String authorizationId);
}
