package pt.marazul.telemetry.domain;

public class AlertAlreadyAcknowledged extends RuntimeException {
    public AlertAlreadyAcknowledged(String message) {
        super(message);
    }
}
