package pt.marazul.support;

import pt.marazul.contract.domain.ContractTerms;
import pt.marazul.contract.domain.ContractVersion;

import java.time.Instant;
import java.time.LocalTime;

public final class ContractFixtures {
    public static final Instant V1_EFFECTIVE_FROM = Instant.parse("1970-01-01T00:00:00Z");

    private ContractFixtures() {
    }

    public static ContractTerms v1Terms() {
        return terms().build();
    }

    public static ContractVersion v1() {
        return new ContractVersion(1, V1_EFFECTIVE_FROM, v1Terms());
    }

    public static Builder terms() {
        return new Builder();
    }

    public static final class Builder {
        private int unlockFeeCents = 100;
        private int perMinuteCents = 5;
        private int depositCents = 2500;
        private int surchargePerMinuteCents = 10;
        private int surchargeToleranceMinutes = 5;
        private int surchargeCapCents = 2500;
        private int slaCriticalHours = 4;
        private int slaNormalHours = 24;
        private int slaPlannedHours = 72;
        private int minimumBatteryPercentage = 25;
        private int pickupWindowMinutes = 15;
        private int maxDurationMinutes = 240;
        private int minimumAge = 16;
        private int adultAge = 18;
        private int consumptionHundredthsPerKm = 150;
        private int consumptionHundredthsPerClimbMeter = 6;
        private int autonomyMarginTenthsPp = 150;
        private LocalTime returnDeadline = LocalTime.of(18, 0);
        private int roundTripSpeedKmh = 15;

        public Builder unlockFeeCents(int value) {
            unlockFeeCents = value;
            return this;
        }

        public Builder perMinuteCents(int value) {
            perMinuteCents = value;
            return this;
        }

        public Builder depositCents(int value) {
            depositCents = value;
            return this;
        }

        public Builder surchargePerMinuteCents(int value) {
            surchargePerMinuteCents = value;
            return this;
        }

        public Builder surchargeToleranceMinutes(int value) {
            surchargeToleranceMinutes = value;
            return this;
        }

        public Builder surchargeCapCents(int value) {
            surchargeCapCents = value;
            return this;
        }

        public Builder slaCriticalHours(int value) {
            slaCriticalHours = value;
            return this;
        }

        public Builder slaNormalHours(int value) {
            slaNormalHours = value;
            return this;
        }

        public Builder slaPlannedHours(int value) {
            slaPlannedHours = value;
            return this;
        }

        public Builder minimumBatteryPercentage(int value) {
            minimumBatteryPercentage = value;
            return this;
        }

        public Builder pickupWindowMinutes(int value) {
            pickupWindowMinutes = value;
            return this;
        }

        public Builder maxDurationMinutes(int value) {
            maxDurationMinutes = value;
            return this;
        }

        public Builder minimumAge(int value) {
            minimumAge = value;
            return this;
        }

        public Builder adultAge(int value) {
            adultAge = value;
            return this;
        }

        public Builder consumptionHundredthsPerKm(int value) {
            consumptionHundredthsPerKm = value;
            return this;
        }

        public Builder consumptionHundredthsPerClimbMeter(int value) {
            consumptionHundredthsPerClimbMeter = value;
            return this;
        }

        public Builder autonomyMarginTenthsPp(int value) {
            autonomyMarginTenthsPp = value;
            return this;
        }

        public Builder returnDeadline(LocalTime value) {
            returnDeadline = value;
            return this;
        }

        public Builder roundTripSpeedKmh(int value) {
            roundTripSpeedKmh = value;
            return this;
        }

        public ContractTerms build() {
            return new ContractTerms(unlockFeeCents, perMinuteCents, depositCents, surchargePerMinuteCents,
                    surchargeToleranceMinutes, surchargeCapCents, slaCriticalHours, slaNormalHours, slaPlannedHours,
                    minimumBatteryPercentage, pickupWindowMinutes, maxDurationMinutes, minimumAge, adultAge,
                    consumptionHundredthsPerKm, consumptionHundredthsPerClimbMeter, autonomyMarginTenthsPp,
                    returnDeadline, roundTripSpeedKmh);
        }
    }
}
