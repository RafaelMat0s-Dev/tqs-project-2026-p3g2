package pt.marazul.fleet.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class DemoFleetTest {
    private static final List<String> SIMULATOR_HUBS =
            List.of("hotel-alvina-mar", "praia-da-ribeira", "sao-bras", "hub-4", "hub-5", "hub-6");

    @Test
    void sixtyVehiclesHaveTheSimulatorCodesFromB01ToB60() {
        List<DemoVehicle> plan = DemoFleet.plan(60, SIMULATOR_HUBS);

        assertThat(plan).hasSize(60);
        assertThat(plan.getFirst().code()).isEqualTo("B-01");
        assertThat(plan.getLast().code()).isEqualTo("B-60");
        assertThat(plan).extracting(DemoVehicle::code).doesNotHaveDuplicates();
    }

    @ParameterizedTest
    @CsvSource({
        "B-01, hub-5",
        "B-02, hub-6",
        "B-03, hotel-alvina-mar",
        "B-04, praia-da-ribeira",
        "B-05, sao-bras",
        "B-06, hub-4",
        "B-07, hub-5",
        "B-17, sao-bras",
        "B-59, sao-bras",
        "B-60, hub-4"
    })
    void eachVehicleStartsAtTheHubTheSimulatorGivesIt(String code, String hub) {
        assertThat(DemoFleet.plan(60, SIMULATOR_HUBS)).filteredOn(vehicle -> vehicle.code().equals(code))
                .singleElement().extracting(DemoVehicle::hubCode).isEqualTo(hub);
    }

    @Test
    void sixtyVehiclesAreSpreadTenPerHub() {
        Map<String, Long> perHub = DemoFleet.plan(60, SIMULATOR_HUBS).stream()
                .collect(Collectors.groupingBy(DemoVehicle::hubCode, Collectors.counting()));

        assertThat(perHub).hasSize(6).allSatisfy((hub, count) -> assertThat(count).isEqualTo(10L));
    }

    @ParameterizedTest
    @CsvSource({
        "B-01, E_BIKE",
        "B-54, E_BIKE",
        "B-55, CARGO",
        "B-60, CARGO"
    })
    void theLastVehicleOfEachHubIsACargoBike(String code, String type) {
        assertThat(DemoFleet.plan(60, SIMULATOR_HUBS)).filteredOn(vehicle -> vehicle.code().equals(code))
                .singleElement().extracting(DemoVehicle::type).isEqualTo(type);
    }

    @Test
    void thereIsExactlyOneCargoBikePerHub() {
        List<DemoVehicle> cargo = DemoFleet.plan(60, SIMULATOR_HUBS).stream()
                .filter(vehicle -> vehicle.type().equals(DemoFleet.CARGO)).toList();

        assertThat(cargo).extracting(DemoVehicle::hubCode).containsExactlyInAnyOrderElementsOf(SIMULATOR_HUBS);
    }

    @ParameterizedTest
    @CsvSource({"11, 0", "12, 6"})
    void cargoBikesOnlyExistWhenEachHubHasAtLeastTwoVehicles(int size, long cargo) {
        assertThat(DemoFleet.plan(size, SIMULATOR_HUBS)).filteredOn(vehicle -> vehicle.type().equals(DemoFleet.CARGO))
                .hasSize((int) cargo);
    }

    @ParameterizedTest
    @CsvSource({"0, 0", "1, 1", "999, 999"})
    void theFleetSizeCanGoFromZeroTo999(int size, int expected) {
        assertThat(DemoFleet.plan(size, SIMULATOR_HUBS)).hasSize(expected);
    }

    @Test
    void codesAboveNinetyNineUseThreeDigitsAsTheSimulatorDoes() {
        assertThat(DemoFleet.plan(100, SIMULATOR_HUBS).getLast().code()).isEqualTo("B-100");
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 1000})
    void aFleetSizeOutsideTheCodeRangeIsRejected(int size) {
        assertThatIllegalArgumentException().isThrownBy(() -> DemoFleet.plan(size, SIMULATOR_HUBS));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "hotel-alvina-mar,", "hotel-alvina-mar,hotel-alvina-mar"})
    void aHubListThatIsEmptyBlankOrRepeatedIsRejected(String hubs) {
        List<String> list = hubs.isEmpty() ? List.of() : Arrays.asList(hubs.split(",", -1));

        assertThatIllegalArgumentException().isThrownBy(() -> DemoFleet.plan(60, list));
    }

    @Test
    void aMissingHubListOrAMissingHubIsRejected() {
        assertThatIllegalArgumentException().isThrownBy(() -> DemoFleet.plan(60, null));
        assertThatIllegalArgumentException().isThrownBy(() -> DemoFleet.plan(60, Arrays.asList("sao-bras", null)));
    }
}
