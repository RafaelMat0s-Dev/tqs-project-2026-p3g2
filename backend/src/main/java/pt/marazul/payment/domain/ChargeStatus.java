package pt.marazul.payment.domain;

public enum ChargeStatus {
    SETTLING, CAPTURED, CHARGED, PENDING, FAILED;

    public boolean isFinal() {
        return this == CAPTURED || this == CHARGED || this == PENDING;
    }
}
