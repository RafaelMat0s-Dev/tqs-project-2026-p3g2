package pt.marazul.booking.application;

import java.time.Duration;

public interface BookingTermsPort {
    BookingTerms current();

    record BookingTerms(int minimumBatteryPercentage, Duration pickupWindow, Duration maxDuration, long depositCents,
                        int contractVersion) {
    }
}
