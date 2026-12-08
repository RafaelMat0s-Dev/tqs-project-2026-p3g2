package pt.marazul.booking.application;

public interface DepositPort {
    /** Devolve o id da autorização; lança {@link DepositRefused} se o pagamento for recusado. */
    String preAuthorize(String guestId, long amountCents, String paymentMethod);

    void release(String authorizationId);
}
