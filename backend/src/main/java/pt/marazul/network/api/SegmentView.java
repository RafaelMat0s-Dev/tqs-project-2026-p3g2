package pt.marazul.network.api;

import java.math.BigDecimal;

public record SegmentView(String fromCode, String toCode, int distanceMeters, int climbMeters, int descentMeters,
                          BigDecimal consumptionPp) {
}
