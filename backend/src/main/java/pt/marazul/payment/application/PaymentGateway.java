package pt.marazul.payment.application;

public interface PaymentGateway {
    String preAuthorize(String customerRef, long amountCents, String paymentMethod);

    void release(String authorizationId);

    void captureAndReleaseRest(String authorizationId, long amountCents, String idempotencyKey);

    void chargeApart(String customerRef, String authorizationId, long amountCents, String idempotencyKey);
}
