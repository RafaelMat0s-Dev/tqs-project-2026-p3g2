package pt.marazul.network.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import pt.marazul.shared.domain.BusinessRuleViolation;

import java.math.BigDecimal;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SegmentTest {
    private static final ConsumptionRates CONTRACT_V1 = new ConsumptionRates(150, 6);
    private static final String HOTEL = "hotel-alvina-mar";
    private static final String BEACH = "praia-da-ribeira";

    @ParameterizedTest(name = "{0} m com {1} m de subida e {2} m de descida consomem {3} pp")
    @CsvSource({
            "7000, 60, 10, 14.1",
            "7000, 10, 60, 11.1",
            "6200, 410, 0, 33.9",
            "6200, 0, 410, 9.3"})
    void consumptionComesFromDistanceAndClimb(int distance, int climb, int descent, String expected) {
        Segment segment = new Segment(HOTEL, BEACH, distance, climb, descent);

        assertThat(segment.consumptionPp(CONTRACT_V1)).isEqualByComparingTo(new BigDecimal(expected));
    }

    @Test
    void descentDoesNotRecoverCharge() {
        Segment withoutDescent = new Segment(HOTEL, BEACH, 7000, 60, 0);
        Segment withLongDescent = new Segment(HOTEL, BEACH, 7000, 60, 500);

        assertThat(withLongDescent.consumptionPp(CONTRACT_V1)).isEqualByComparingTo(withoutDescent.consumptionPp(CONTRACT_V1));
    }

    @ParameterizedTest(name = "{0} m sem subida dão {1} pp, arredondado a 0,1 pp")
    @CsvSource({"290, 0.4", "300, 0.5", "310, 0.5"})
    void consumptionIsRoundedToATenthOfAPercentagePoint(int distance, String expected) {
        Segment segment = new Segment(HOTEL, BEACH, distance, 0, 0);

        assertThat(segment.consumptionPp(CONTRACT_V1)).isEqualByComparingTo(new BigDecimal(expected));
    }

    @ParameterizedTest(name = "{0} m com {1} m de subida consomem {2} pp, arredondado a 0,1 pp")
    @CsvSource({
            "7000, 60, 14.1",
            "7053, 58, 14.1",
            "7000, 58, 14.0",
            "7000, 10, 11.1"})
    void consumptionIsRoundedToATenthWithContractRates(int distance, int climb, String expected) {
        Segment segment = new Segment(HOTEL, BEACH, distance, climb, 0);

        assertThat(segment.consumptionPp(CONTRACT_V1)).isEqualByComparingTo(new BigDecimal(expected));
    }

    @Test
    void theRatesComeFromTheContract() {
        Segment segment = new Segment(HOTEL, BEACH, 7000, 60, 10);

        assertThat(segment.consumptionPp(new ConsumptionRates(300, 12))).isEqualByComparingTo("28.2");
    }

    @Test
    void theInverseSwapsClimbAndDescent() {
        Segment inverse = new Segment(HOTEL, BEACH, 7000, 60, 10).inverse();

        assertThat(inverse).isEqualTo(new Segment(BEACH, HOTEL, 7000, 10, 60));
        assertThat(inverse.consumptionPp(CONTRACT_V1)).isEqualByComparingTo("11.1");
    }

    @Test
    void oneMeterIsTheShortestSegment() {
        assertThatCode(() -> new Segment(HOTEL, BEACH, 1, 0, 0)).doesNotThrowAnyException();
    }

    @ParameterizedTest(name = "{0} viola a BR2")
    @MethodSource("invalidSegments")
    void anInvalidSegmentViolatesBr2(String description, String from, String to, int distance, int climb, int descent) {
        assertThatThrownBy(() -> new Segment(from, to, distance, climb, descent))
                .isInstanceOfSatisfying(BusinessRuleViolation.class, error -> assertThat(error.rule()).isEqualTo("BR2"));
    }

    static Stream<Arguments> invalidSegments() {
        return Stream.of(
                Arguments.of("distância de 0 m", HOTEL, BEACH, 0, 60, 10),
                Arguments.of("subida de -1 m", HOTEL, BEACH, 7000, -1, 10),
                Arguments.of("descida de -1 m", HOTEL, BEACH, 7000, 60, -1),
                Arguments.of("origem igual ao destino", HOTEL, HOTEL, 7000, 60, 10),
                Arguments.of("sem origem", " ", BEACH, 7000, 60, 10),
                Arguments.of("sem destino", HOTEL, null, 7000, 60, 10));
    }
}