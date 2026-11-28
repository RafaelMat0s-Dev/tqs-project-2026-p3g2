package pt.marazul.booking.application;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import pt.marazul.booking.domain.HubVehicle;
import pt.marazul.booking.domain.Vehicle;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class VehicleSearchServiceTest {
    private static final String HUB = "hotel-alvina-mar";

    private final HubVehicleCatalog catalog = mock(HubVehicleCatalog.class);
    private final MinimumBatteryPort minimumBattery = mock(MinimumBatteryPort.class);
    private final VehicleSearchService service = new VehicleSearchService(catalog, minimumBattery);

    private static HubVehicle bike(String code, int battery) {
        return new HubVehicle(UUID.randomUUID(), code, HUB, "E_BIKE", battery, Vehicle.Status.AVAILABLE);
    }

    @ParameterizedTest(name = "contrato com mínimo {0} %: {1} bicicleta(s) entre 24 %, 25 % e 30 %")
    @CsvSource({"25, 2", "26, 1", "30, 1", "31, 0"})
    void theMinimumComesFromTheContractPort(int minimum, int expected) {
        when(catalog.availableAt(HUB)).thenReturn(List.of(bike("B-01", 24), bike("B-02", 25), bike("B-03", 30)));
        when(minimumBattery.minimumBatteryPercentage()).thenReturn(minimum);

        assertThat(service.search(HUB, Optional.empty())).hasSize(expected);
    }

    @Test
    void theCatalogIsAskedForTheRequestedHub() {
        when(catalog.availableAt("sao-bras")).thenReturn(List.of());
        when(minimumBattery.minimumBatteryPercentage()).thenReturn(25);

        assertThat(service.search("sao-bras", Optional.of("E_BIKE"))).isEmpty();
        verify(catalog).availableAt("sao-bras");
    }
}
