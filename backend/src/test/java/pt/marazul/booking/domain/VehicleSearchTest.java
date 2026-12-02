package pt.marazul.booking.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class VehicleSearchTest {
    private static final String HUB = "hotel-alvina-mar";

    private static HubVehicle bike(String code, String type, int battery, Vehicle.Status status) {
        return new HubVehicle(UUID.randomUUID(), code, HUB, type, battery, status);
    }

    @ParameterizedTest(name = "mínimo {0} %: bateria {1} % reservável = {2}")
    @CsvSource({
            "25, 24, false",
            "25, 25, true",
            "25, 26, true",
            "30, 29, false",
            "30, 30, true",
            "0, 0, true",
            "100, 99, false",
            "100, 100, true"})
    void theContractMinimumDecidesWhetherABikeIsReservable(int minimum, int battery, boolean reservable) {
        assertThat(VehicleSearch.isReservable(Vehicle.Status.AVAILABLE, battery, minimum)).isEqualTo(reservable);
    }

    @ParameterizedTest
    @EnumSource(value = Vehicle.Status.class, names = "AVAILABLE", mode = EnumSource.Mode.EXCLUDE)
    void onlyAvailableBikesAreReservableEvenWithAFullBattery(Vehicle.Status status) {
        assertThat(VehicleSearch.isReservable(status, 100, 25)).isFalse();
    }

    @Test
    void ofBikesWith24And25PercentOnlyThe25OneIsShown() {
        HubVehicle low = bike("B-01", "E_BIKE", 24, Vehicle.Status.AVAILABLE);
        HubVehicle enough = bike("B-02", "E_BIKE", 25, Vehicle.Status.AVAILABLE);

        assertThat(VehicleSearch.reservable(List.of(low, enough), Optional.empty(), 25)).containsExactly(enough);
    }

    @Test
    void aBikeInMaintenanceIsNotShown() {
        HubVehicle maintenance = bike("B-17", "E_BIKE", 80, Vehicle.Status.MAINTENANCE);
        HubVehicle available = bike("B-18", "E_BIKE", 80, Vehicle.Status.AVAILABLE);

        assertThat(VehicleSearch.reservable(List.of(maintenance, available), Optional.empty(), 25))
                .containsExactly(available);
    }

    @ParameterizedTest
    @ValueSource(strings = {"ELECTRIC", "electric", " ELECTRIC "})
    void theTypeFilterKeepsOnlyTheChosenTypeIgnoringCaseAndSpaces(String type) {
        HubVehicle electric = bike("B-01", "ELECTRIC", 60, Vehicle.Status.AVAILABLE);
        HubVehicle cargo = bike("B-02", "CARGO", 60, Vehicle.Status.AVAILABLE);

        assertThat(VehicleSearch.reservable(List.of(electric, cargo), Optional.of(type), 25)).containsExactly(electric);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = "   ")
    void aBlankTypeShowsEveryType(String type) {
        HubVehicle electric = bike("B-01", "ELECTRIC", 60, Vehicle.Status.AVAILABLE);
        HubVehicle cargo = bike("B-02", "CARGO", 60, Vehicle.Status.AVAILABLE);

        assertThat(VehicleSearch.reservable(List.of(electric, cargo), Optional.ofNullable(type), 25))
                .containsExactlyInAnyOrder(electric, cargo);
    }

    @Test
    void bikesComeWithTheFullestBatteryFirstAndThenByCode() {
        HubVehicle b03 = bike("B-03", "E_BIKE", 50, Vehicle.Status.AVAILABLE);
        HubVehicle b01 = bike("B-01", "E_BIKE", 50, Vehicle.Status.AVAILABLE);
        HubVehicle b02 = bike("B-02", "E_BIKE", 90, Vehicle.Status.AVAILABLE);

        assertThat(VehicleSearch.reservable(List.of(b03, b01, b02), Optional.empty(), 25))
                .containsExactly(b02, b01, b03);
    }

    @Test
    void anEmptyHubGivesAnEmptyList() {
        assertThat(VehicleSearch.reservable(List.of(), Optional.empty(), 25)).isEmpty();
    }
}
