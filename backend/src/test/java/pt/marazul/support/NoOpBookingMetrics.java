package pt.marazul.support;

import pt.marazul.booking.application.BookingMetrics;

public class NoOpBookingMetrics implements BookingMetrics {
    @Override
    public void accepted(Kind kind) { }

    @Override
    public void rejected(Kind kind, String rule) { }

    @Override
    public void cancelled() { }

    @Override
    public void activated() { }

    @Override
    public void activationSkipped() { }
}
