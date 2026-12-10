package pt.marazul.autonomy.domain;

/**
 * BR3: a vehicle reaches a hub destination if its charge covers the outbound consumption plus the margin.
 * BR4: for a point of interest without a hub, the charge must also cover the return.
 */
public final class EligibilityCalculator {
    private EligibilityCalculator() {
    }

    /** Smallest whole battery percentage that covers the consumption and the margin (both in tenths of pp). */
    public static int requiredBatteryPercentage(int consumptionTenthsPp, int marginTenthsPp) {
        requireNotNegative(consumptionTenthsPp, marginTenthsPp);
        return Math.ceilDiv(consumptionTenthsPp + marginTenthsPp, 10);
    }

    public static boolean isEligible(int batteryPercentage, int consumptionTenthsPp, int marginTenthsPp) {
        requireNotNegative(consumptionTenthsPp, marginTenthsPp);
        if (batteryPercentage < 0 || batteryPercentage > 100) {
            throw new IllegalArgumentException("battery percentage out of range: " + batteryPercentage);
        }
        return batteryPercentage * 10 >= consumptionTenthsPp + marginTenthsPp;
    }

    /** BR4: for a point of interest, the charge must cover the outbound and the return consumption plus the margin. */
    public static int requiredRoundTripPercentage(int outboundTenthsPp, int returnTenthsPp, int marginTenthsPp) {
        requireNotNegative(outboundTenthsPp, returnTenthsPp);
        return requiredBatteryPercentage(outboundTenthsPp + returnTenthsPp, marginTenthsPp);
    }

    public static boolean isEligibleForRoundTrip(int batteryPercentage, int outboundTenthsPp, int returnTenthsPp,
                                                 int marginTenthsPp) {
        requireNotNegative(outboundTenthsPp, returnTenthsPp);
        return isEligible(batteryPercentage, outboundTenthsPp + returnTenthsPp, marginTenthsPp);
    }

    public static boolean isBreached(int batteryPercentage, int requirementTenthsPp) {
        return batteryPercentage * 10 < requirementTenthsPp;
    }

    private static void requireNotNegative(int consumptionTenthsPp, int marginTenthsPp) {
        if (consumptionTenthsPp < 0 || marginTenthsPp < 0) {
            throw new IllegalArgumentException("consumption and margin must not be negative");
        }
    }
}
