package pt.marazul.autonomy.application;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import pt.marazul.autonomy.application.Route;

import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class AutonomyServiceTest {
    private static final String HOTEL = "hotel-alvina-mar";
    private static final String PRAIA = "praia-da-ribeira";
    private static final String SAO_BRAS = "sao-bras";

    /** Troços em memória; só existe hotel -> praia (o inverso é decidido pelo adaptador real). */
    private final Map<String, Integer> segments = Map.of(HOTEL + ">" + PRAIA, 141, HOTEL + ">" + HOTEL, 0);
    private final RouteConsumptionPort consumption =
            (from, to) -> Optional.ofNullable(segments.get(from + ">" + to));

    private AutonomyService service(int marginTenthsPp) {
        return new AutonomyService(consumption, () -> marginTenthsPp);
    }

    @Test
    void consumption14Point1PlusMargin15RequiresAMinimumOf30Percent() {
        assertThat(service(150).route(HOTEL, PRAIA)).contains(new Route(141, 30));
    }

    @Test
    void theDestinationIsStrippedBeforeLookingUpTheRoute() {
        assertThat(service(150).route(HOTEL, "  " + PRAIA + " ")).contains(new Route(141, 30));
    }

    @ParameterizedTest(name = "consumo {0} e margem {1} (décimas de pp) exigem {2} %")
    @CsvSource({"141, 150, 30", "141, 0, 15", "140, 0, 14", "141, 9, 15", "141, 10, 16", "0, 0, 0", "0, 150, 15"})
    void theRequiredBatteryIsTheCeilingOfConsumptionPlusMargin(int consumptionTenths, int margin, int required) {
        RouteConsumptionPort fixed = (from, to) -> Optional.of(consumptionTenths);

        assertThat(new AutonomyService(fixed, () -> margin).route(HOTEL, PRAIA))
                .contains(new Route(consumptionTenths, required));
    }

    @Test
    void theMarginIsReadFromThePortOnEveryCallSoAContractChangeApplies() {
        int[] margin = {150};
        AutonomyService service = new AutonomyService(consumption, () -> margin[0]);

        assertThat(service.route(HOTEL, PRAIA)).map(Route::requiredBatteryPercentage).contains(30);
        margin[0] = 0;
        assertThat(service.route(HOTEL, PRAIA)).map(Route::requiredBatteryPercentage).contains(15);
    }

    @Test
    void withoutASegmentThereIsNoRoute() {
        assertThat(service(150).route(HOTEL, SAO_BRAS)).isEmpty();
    }

    @Test
    void theSameHubAsOriginAndDestinationIsNoRoute() {
        assertThat(service(150).route(HOTEL, HOTEL)).isEmpty();
    }

    @ParameterizedTest(name = "destino \"{0}\" não é um percurso")
    @ValueSource(strings = {"", " "})
    void aBlankDestinationIsNoRoute(String destination) {
        assertThat(service(150).route(HOTEL, destination)).isEmpty();
    }

    @Test
    void aNullDestinationIsNoRoute() {
        assertThat(service(150).route(HOTEL, null)).isEmpty();
    }
}
