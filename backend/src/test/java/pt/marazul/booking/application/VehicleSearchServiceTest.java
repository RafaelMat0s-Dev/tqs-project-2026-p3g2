package pt.marazul.booking.application;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import pt.marazul.booking.domain.HubVehicle;
import pt.marazul.booking.domain.Vehicle;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class VehicleSearchServiceTest {
    private static final String HUB = "hotel-alvina-mar";

    private final HubVehicleCatalog catalog = mock(HubVehicleCatalog.class);
    private final MinimumBatteryPort minimumBattery = mock(MinimumBatteryPort.class);
    private final DestinationEligibilityPort destinations = mock(DestinationEligibilityPort.class);
    private final VehicleSearchService service = new VehicleSearchService(catalog, minimumBattery, destinations);

    private static HubVehicle bike(String code, int battery) {
        return new HubVehicle(UUID.randomUUID(), code, HUB, "E_BIKE", battery, Vehicle.Status.AVAILABLE);
    }

    @ParameterizedTest(name = "contrato com mínimo {0} %: {1} bicicleta(s) entre 24 %, 25 % e 30 %")
    @CsvSource({"25, 2", "26, 1", "30, 1", "31, 0"})
    void theMinimumComesFromTheContractPort(int minimum, int expected) {
        when(catalog.availableAt(HUB)).thenReturn(List.of(bike("B-01", 24), bike("B-02", 25), bike("B-03", 30)));
        when(minimumBattery.minimumBatteryPercentage()).thenReturn(minimum);

        assertThat(service.search(HUB, Optional.empty(), Optional.empty())).hasSize(expected);
    }

    @Test
    void theCatalogIsAskedForTheRequestedHub() {
        when(catalog.availableAt("sao-bras")).thenReturn(List.of());
        when(minimumBattery.minimumBatteryPercentage()).thenReturn(25);

        assertThat(service.search("sao-bras", Optional.of("E_BIKE"), Optional.empty())).isEmpty();
        verify(catalog).availableAt("sao-bras");
    }

    private static final String DEST = "praia-da-ribeira";

    private void routeNeeds(Integer required) {
        when(minimumBattery.minimumBatteryPercentage()).thenReturn(25);
        when(destinations.requiredBatteryPercentage(HUB, DEST)).thenReturn(Optional.ofNullable(required));
    }

    @ParameterizedTest(name = "percurso a exigir 30 %: bicicleta a {0} % aparece = {1}")
    @CsvSource({"29, false", "30, true", "31, true"})
    void theRouteMinimumDecidesWhatIsEligible(int battery, boolean eligible) {
        routeNeeds(30);
        when(catalog.availableAt(HUB)).thenReturn(List.of(bike("B-17", battery)));

        assertThat(service.search(HUB, Optional.empty(), Optional.of(DEST))).hasSize(eligible ? 1 : 0);
    }

    @Test
    void theContractMinimumStillAppliesWhenTheRouteNeedsLess() {
        routeNeeds(20);
        when(catalog.availableAt(HUB)).thenReturn(List.of(bike("B-17", 22), bike("B-18", 25)));

        assertThat(service.search(HUB, Optional.empty(), Optional.of(DEST))).extracting(HubVehicle::code)
                .containsExactly("B-18");
    }

    @Test
    void withoutAKnownRouteTheListIsEmptyEvenForAFullBike() {
        routeNeeds(null);
        when(catalog.availableAt(HUB)).thenReturn(List.of(bike("B-17", 100)));

        assertThat(service.search(HUB, Optional.empty(), Optional.of(DEST))).isEmpty();
    }

    @ParameterizedTest(name = "destino \"{0}\" não consulta o percurso")
    @ValueSource(strings = {"", " ", "   "})
    void aBlankDestinationBehavesAsNoDestination(String blank) {
        when(minimumBattery.minimumBatteryPercentage()).thenReturn(25);
        when(catalog.availableAt(HUB)).thenReturn(List.of(bike("B-17", 25)));

        assertThat(service.search(HUB, Optional.empty(), Optional.of(blank))).hasSize(1);
        verify(destinations, never()).requiredBatteryPercentage(any(), any());
    }

    @Test
    void typeAndDestinationCombine() {
        routeNeeds(30);
        when(catalog.availableAt(HUB)).thenReturn(List.of(
                bike("B-17", 40),
                new HubVehicle(UUID.randomUUID(), "B-30", HUB, "CARGO", 40, Vehicle.Status.AVAILABLE),
                new HubVehicle(UUID.randomUUID(), "B-31", HUB, "CARGO", 29, Vehicle.Status.AVAILABLE)));

        assertThat(service.search(HUB, Optional.of("CARGO"), Optional.of(DEST))).extracting(HubVehicle::code)
                .containsExactly("B-30");
    }
}
