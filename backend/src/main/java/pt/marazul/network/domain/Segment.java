package pt.marazul.network.domain;

import java.math.BigDecimal;

import pt.marazul.shared.domain.BusinessRuleViolation;

public record Segment(String fromCode, String toCode, int distanceMeters, int climbMeters, int descentMeters) {
    private static final long METERS_PER_KM = 1_000;
    private static final long UNITS_PER_TENTH_OF_PP = 10_000;

    public Segment {
        require(fromCode != null && !fromCode.isBlank() && toCode != null && !toCode.isBlank(),
                "O troço precisa de um local de origem e de um local de destino.");
        require(!fromCode.equals(toCode), "O troço tem de ligar dois locais diferentes.");
        require(distanceMeters > 0, "A distância do troço tem de ser maior do que 0 m.");
        require(climbMeters >= 0 && descentMeters >= 0, "A subida e a descida não podem ser negativas.");
    }

    public Segment inverse() {
        return new Segment(toCode, fromCode, distanceMeters, descentMeters, climbMeters);
    }

    public BigDecimal consumptionPp(ConsumptionRates rates) {
        long units = (long) rates.hundredthsPerKm() * distanceMeters
                + (long) rates.hundredthsPerClimbMeter() * climbMeters * METERS_PER_KM;
        long tenths = (units + UNITS_PER_TENTH_OF_PP / 2) / UNITS_PER_TENTH_OF_PP;
        return BigDecimal.valueOf(tenths, 1);
    }

    private static void require(boolean valid, String message) {
        if (!valid) {
            throw new BusinessRuleViolation("BR2", message);
        }
    }
}
