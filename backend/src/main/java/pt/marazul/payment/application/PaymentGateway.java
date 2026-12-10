package pt.marazul.payment.application;

public interface PaymentGateway {
    String preAuthorize(String customerRef, long amountCents, String paymentMethod);

    void release(String authorizationId);

    void capture(String authorizationId, long amountCents);

    void charge(String customerRef, String authorizationId, long amountCents);
}
