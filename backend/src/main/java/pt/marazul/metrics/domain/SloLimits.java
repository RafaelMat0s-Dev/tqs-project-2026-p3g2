package pt.marazul.metrics.domain;

/** Quality objectives from the specification (section 4.2), not business rules. */
public final class SloLimits {
    public static final long TELEMETRY_DELAY_MILLIS = 5000;
    public static final long SERVER_ERROR_PERCENT = 1;

    private SloLimits() {
    }
}
