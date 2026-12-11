package pt.marazul.network.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import pt.marazul.shared.domain.BusinessRuleViolation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LocationTest {
    private static final String HOTEL = "hotel-alvina-mar";
    private static final String VIEWPOINT = "miradouro-da-costa-norte";
    private static final double LATITUDE = 32.65;
    private static final double LONGITUDE = -16.91;

    private static Location hubWith(Integer docks) {
        return Location.hub(HOTEL, "Hotel Alvina Mar", LATITUDE, LONGITUDE, docks);
    }

    private static void assertViolates(String rule, Runnable creation) {
        assertThatThrownBy(creation::run)
                .isInstanceOfSatisfying(BusinessRuleViolation.class, error -> assertThat(error.rule()).isEqualTo(rule));
    }

    @ParameterizedTest(name = "um hub com {0} docas é aceite")
    @ValueSource(ints = {4, 40})
    void aHubHasBetween4And40Docks(int docks) {
        Location hub = hubWith(docks);

        assertThat(hub.kind()).isEqualTo(LocationKind.HUB);
        assertThat(hub.docks()).isEqualTo(docks);
    }

    @ParameterizedTest(name = "um hub com {0} docas viola a BR12")
    @ValueSource(ints = {3, 41, 0, -1})
    void aHubOutsideTheDockRangeViolatesBr12(int docks) {
        assertViolates("BR12", () -> hubWith(docks));
    }

    @ParameterizedTest(name = "um hub sem número de docas viola a BR12")
    @NullSource
    void aHubWithoutDocksViolatesBr12(Integer docks) {
        assertViolates("BR12", () -> hubWith(docks));
    }

    @Test
    void theDockLimitsAreTheOnesInTheSpecification() {
        assertThat(Location.MIN_DOCKS).isEqualTo(4);
        assertThat(Location.MAX_DOCKS).isEqualTo(40);
    }

    @Test
    void aPointOfInterestHasNoDocksAndIsNotAReturnPoint() {
        Location viewpoint = Location.pointOfInterest(VIEWPOINT, "Miradouro da Costa Norte", LATITUDE, LONGITUDE);

        assertThat(viewpoint.kind()).isEqualTo(LocationKind.POINT_OF_INTEREST);
        assertThat(viewpoint.docks()).isNull();
        assertThat(viewpoint.acceptsReturns()).isFalse();
    }

    @Test
    void aHubIsAReturnPoint() {
        assertThat(hubWith(12).acceptsReturns()).isTrue();
    }

    @Test
    void aPointOfInterestWithDocksIsRefused() {
        assertViolates(Location.RULE, () -> new Location(VIEWPOINT, "Miradouro da Costa Norte",
                LocationKind.POINT_OF_INTEREST, LATITUDE, LONGITUDE, 12));
    }

    @Test
    void aLocationWithoutKindIsRefused() {
        assertViolates(Location.RULE, () -> new Location(HOTEL, "Hotel Alvina Mar", null, LATITUDE, LONGITUDE, 12));
    }

    @ParameterizedTest(name = "{0} docas com {1} bicicletas deixam {2} docas livres")
    @CsvSource({"12, 5, 7", "12, 0, 12", "12, 12, 0", "12, 13, 0"})
    void freeDocksAreTheDocksMinusTheParkedVehicles(int docks, int parked, int free) {
        assertThat(hubWith(docks).freeDocks(parked)).isEqualTo(free);
    }

    @Test
    void aPointOfInterestHasNoFreeDocks() {
        Location viewpoint = Location.pointOfInterest(VIEWPOINT, "Miradouro da Costa Norte", LATITUDE, LONGITUDE);

        assertThat(viewpoint.freeDocks(0)).isZero();
    }

    @ParameterizedTest(name = "latitude {0} e longitude {1} são aceites")
    @CsvSource({"-90, -180", "90, 180", "0, 0"})
    void coordinatesOnTheLimitsAreAccepted(double latitude, double longitude) {
        assertThatCode(() -> Location.hub(HOTEL, "Hotel Alvina Mar", latitude, longitude, 12)).doesNotThrowAnyException();
    }

    @ParameterizedTest(name = "latitude {0} e longitude {1} são recusadas")
    @CsvSource({"-90.000001, 0", "90.000001, 0", "0, -180.000001", "0, 180.000001", "NaN, 0", "0, NaN"})
    void coordinatesOutsideTheEarthAreRefused(double latitude, double longitude) {
        assertViolates(Location.RULE, () -> Location.hub(HOTEL, "Hotel Alvina Mar", latitude, longitude, 12));
    }

    @ParameterizedTest(name = "o código \"{0}\" é recusado")
    @ValueSource(strings = {"", " ", "Hotel", "hotel alvina", "-hotel", "hotel-", "hotel--mar", "hotel_mar"})
    void invalidCodesAreRefused(String code) {
        assertViolates(Location.RULE, () -> Location.hub(code, "Hotel Alvina Mar", LATITUDE, LONGITUDE, 12));
    }

    @Test
    void aMissingCodeIsRefused() {
        assertViolates(Location.RULE, () -> Location.hub(null, "Hotel Alvina Mar", LATITUDE, LONGITUDE, 12));
    }

    @Test
    void aCodeHasAtMost64Characters() {
        assertThatCode(() -> Location.hub("h".repeat(64), "Hotel Alvina Mar", LATITUDE, LONGITUDE, 12))
                .doesNotThrowAnyException();
        assertViolates(Location.RULE, () -> Location.hub("h".repeat(65), "Hotel Alvina Mar", LATITUDE, LONGITUDE, 12));
    }

    @Test
    void aNameIsRequiredAndHasAtMost120Characters() {
        assertThatCode(() -> Location.hub(HOTEL, "n".repeat(120), LATITUDE, LONGITUDE, 12)).doesNotThrowAnyException();
        assertViolates(Location.RULE, () -> Location.hub(HOTEL, "n".repeat(121), LATITUDE, LONGITUDE, 12));
        assertViolates(Location.RULE, () -> Location.hub(HOTEL, " ", LATITUDE, LONGITUDE, 12));
        assertViolates(Location.RULE, () -> Location.hub(HOTEL, null, LATITUDE, LONGITUDE, 12));
    }

    @ParameterizedTest(name = "lotação {0} com {1} estacionadas é aceite")
    @CsvSource({"4, 0", "4, 4", "10, 10", "40, 10"})
    void withDocksAcceptsCapacityAtOrAboveParkedBikesWithinLimits(int newDocks, int parked) {
        Location updated = hubWith(12).withDocks(newDocks, parked);

        assertThat(updated.docks()).isEqualTo(newDocks);
        assertThat(updated.freeDocks(parked)).isEqualTo(newDocks - parked);
    }

    @ParameterizedTest(name = "lotação {0} com {1} estacionadas viola BR12")
    @CsvSource({"3, 0", "41, 0", "9, 10", "8, 10"})
    void withDocksRejectsOutOfRangeOrBelowParkedBikesWithBr12(int newDocks, int parked) {
        assertViolates("BR12", () -> hubWith(12).withDocks(newDocks, parked));
    }

    @Test
    void withDocksRejectsPointOfInterestWithBr12() {
        Location viewpoint = Location.pointOfInterest(VIEWPOINT, "Miradouro da Costa Norte", LATITUDE, LONGITUDE);

        assertViolates("BR12", () -> viewpoint.withDocks(10, 0));
    }
}
