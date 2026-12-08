package pt.marazul.fleet.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class LowBatteryTest {
    private static final Instant READING_AT = Instant.parse("2026-11-20T14:31:07Z");

    private static Vehicle withBattery(int percentage) {
        return Vehicle.register(UUID.randomUUID(), "B-17", "E_BIKE", "hotel-alvina-mar")
                .withBattery(percentage, READING_AT);
    }

    @ParameterizedTest(name = "{0} % com mínimo de {1} % é baixa: {2}")
    @CsvSource({
            "24,25,true",
            "25,25,false",
            "26,25,false",
            "0,25,true",
            "100,25,false",
            "29,30,true",
            "30,30,false",
            "0,0,false",
            "99,100,true",
            "100,100,false"})
    void batteryIsLowOnlyBelowTheContractMinimum(int percentage, int minimum, boolean low) {
        assertThat(withBattery(percentage).hasLowBattery(minimum)).isEqualTo(low);
    }

    @Test
    void vehicleWithoutAnyReadingIsNotReportedAsLow() {
        Vehicle unknown = Vehicle.register(UUID.randomUUID(), "B-17", "E_BIKE", "hotel-alvina-mar");

        assertThat(unknown.batteryPercentage()).isNull();
        assertThat(unknown.hasLowBattery(25)).isFalse();
    }
}
