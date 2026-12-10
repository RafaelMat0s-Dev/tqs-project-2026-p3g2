package pt.marazul.network.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class LocationDistanceTest {
    private static final double LATITUDE = 32.64;
    private static final double LONGITUDE = -16.92;

    private final Location praiaDaRibeira = Location.hub("praia-da-ribeira", "Praia da Ribeira", LATITUDE, LONGITUDE, 12);

    private static Location hubAt(double latitude, double longitude) {
        return Location.hub("sao-bras", "São Brás", latitude, longitude, 12);
    }

    @Test
    void aLocationIsZeroMetresFromItself() {
        assertThat(praiaDaRibeira.distanceMetersTo(praiaDaRibeira)).isZero();
    }

    @Test
    void saoBrasIs650MetresFromPraiaDaRibeira() {
        assertThat(praiaDaRibeira.distanceMetersTo(hubAt(32.6458456, LONGITUDE))).isEqualTo(650);
    }

    @ParameterizedTest(name = "a latitude {0} fica a {1} m")
    @CsvSource({
            "32.6489842, 999",
            "32.6489932, 1000",
            "32.6490022, 1001"
    })
    void distancesAroundOneKilometreAreRoundedToTheMetre(double latitude, long metres) {
        assertThat(praiaDaRibeira.distanceMetersTo(hubAt(latitude, LONGITUDE))).isEqualTo(metres);
    }

    @Test
    void theDistanceIsTheSameInBothDirections() {
        Location saoBras = hubAt(32.6458456, -16.9150);

        assertThat(praiaDaRibeira.distanceMetersTo(saoBras)).isEqualTo(saoBras.distanceMetersTo(praiaDaRibeira));
    }

    @Test
    void oneDegreeOfLatitudeIsAbout111Kilometres() {
        Location equator = Location.hub("equador", "Equador", 0, 0, 12);
        Location oneDegreeNorth = Location.hub("um-grau-norte", "Um grau a norte", 1, 0, 12);

        assertThat(equator.distanceMetersTo(oneDegreeNorth)).isEqualTo(111_195);
    }

    @Test
    void aPointOfInterestAlsoHasADistance() {
        Location viewpoint = Location.pointOfInterest("miradouro-da-costa-norte", "Miradouro da Costa Norte", 32.6458456, LONGITUDE);

        assertThat(praiaDaRibeira.distanceMetersTo(viewpoint)).isEqualTo(650);
    }
}
