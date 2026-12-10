package pt.marazul.booking.application;

public interface BookingMetrics {
    enum Kind { IMMEDIATE, SCHEDULED }

    void accepted(Kind kind);

    void rejected(Kind kind, String rule);

    void cancelled();

    void activated();

    void activationSkipped();
}
