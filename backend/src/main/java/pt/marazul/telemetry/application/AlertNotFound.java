package pt.marazul.telemetry.application;

public class AlertNotFound extends RuntimeException {
    public AlertNotFound(String message) {
        super(message);
    }
}
