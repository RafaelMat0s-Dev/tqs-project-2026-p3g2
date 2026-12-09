package pt.marazul.booking.domain;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class VehicleTest {
    @ParameterizedTest(name = "{0} em serviço = {1}")
    @CsvSource({"AVAILABLE, true", "RESERVED, true", "IN_USE, true", "MAINTENANCE, false", "DISABLED, false", "RETIRED, false"})
    void onlyVehiclesOutOfMaintenanceDisabledAndRetiredAreInService(Vehicle.Status status, boolean inService) {
        assertThat(new Vehicle(UUID.randomUUID(), "B-17", "hotel-alvina-mar", "E_BIKE", 80, status).inService()).isEqualTo(inService);
    }
}
