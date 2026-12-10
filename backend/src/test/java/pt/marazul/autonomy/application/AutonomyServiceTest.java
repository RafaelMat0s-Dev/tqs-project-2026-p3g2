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
    private static final String MIRADOURO = "miradouro-da-costa-norte";
    private static final String MIRANTE_SEM_REGRESSO = "mirante-sem-regresso";
    private static final String DESCONHECIDO = "sitio-desconhecido";

    /** Troços em memória: o Miradouro tem ida (33,9 pp) e regresso (9,3 pp); o mirante só tem ida. */
    private final Map<String, Integer> segments = Map.of(
            HOTEL + ">" + PRAIA, 141, PRAIA + ">" + HOTEL, 200, HOTEL + ">" + HOTEL, 0,
            HOTEL + ">" + MIRADOURO, 339, MIRADOURO + ">" + HOTEL, 93,
            HOTEL + ">" + MIRANTE_SEM_REGRESSO, 100, HOTEL + ">" + DESCONHECIDO, 141);
    private final RouteConsumptionPort consumption =
            (from, to) -> Optional.ofNullable(segments.get(from + ">" + to));
    private final Map<String, Boolean> locations = Map.of(
            HOTEL, true, PRAIA, true, SAO_BRAS, true, MIRADOURO, false, MIRANTE_SEM_REGRESSO, false);
    private final DestinationPort destinations = code -> Optional.ofNullable(locations.get(code))
            .map(hasHub -> new DestinationPort.Destination(code, hasHub));

    private AutonomyService service(int marginTenthsPp) {
        return new AutonomyService(consumption, () -> marginTenthsPp, destinations);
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

        assertThat(new AutonomyService(fixed, () -> margin, destinations).route(HOTEL, PRAIA))
                .contains(new Route(consumptionTenths, required));
    }

    @Test
    void theMarginIsReadFromThePortOnEveryCallSoAContractChangeApplies() {
        int[] margin = {150};
        AutonomyService service = new AutonomyService(consumption, () -> margin[0], destinations);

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

    @Test
    void theMiradouroWithoutAHubRequires33Point9Plus9Point3Plus15SoAMinimumOf59Percent() {
        assertThat(service(150).route(HOTEL, MIRADOURO)).contains(new Route(432, 59));
    }

    @ParameterizedTest(name = "Miradouro com margem {0} exige {1} %")
    @CsvSource({"150, 59", "0, 44", "168, 60", "169, 61"})
    void theRoundTripUsesTheMarginOfThePort(int margin, int required) {
        assertThat(service(margin).route(HOTEL, MIRADOURO)).map(Route::requiredBatteryPercentage).contains(required);
    }

    @Test
    void aDestinationWithAHubCountsOnlyTheOutboundEvenIfThereIsAReturnSegment() {
        assertThat(service(150).route(HOTEL, PRAIA)).contains(new Route(141, 30));
    }

    @Test
    void aPointOfInterestWithoutAReturnSegmentIsNoRoute() {
        assertThat(service(150).route(HOTEL, MIRANTE_SEM_REGRESSO)).isEmpty();
    }

    @Test
    void anUnknownLocationKeepsTheOutboundRoute() {
        assertThat(service(150).route(HOTEL, DESCONHECIDO)).contains(new Route(141, 30));
    }
}
