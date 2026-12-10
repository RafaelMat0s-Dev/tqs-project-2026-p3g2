package pt.marazul.network.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AlternativeHubsTest {
    private static final double LATITUDE = 32.64;
    private static final double LONGITUDE = -16.92;
    private static final long RADIUS = 1000;

    private final Location praiaDaRibeira = hub("praia-da-ribeira", "Praia da Ribeira", LATITUDE);
    private final Location saoBras650 = hub("sao-bras", "São Brás", 32.6458456);

    private static Location hub(String code, String name, double latitude) {
        return Location.hub(code, name, latitude, LONGITUDE, 12);
    }

    private Map<Location, Integer> freeDocks(Object... locationsAndFreeDocks) {
        Map<Location, Integer> network = new LinkedHashMap<>();
        network.put(praiaDaRibeira, 0);
        for (int i = 0; i < locationsAndFreeDocks.length; i += 2) {
            network.put((Location) locationsAndFreeDocks[i], (Integer) locationsAndFreeDocks[i + 1]);
        }
        return network;
    }

    @Test
    void saoBrasAt650MetresWithFreeDocksIsProposed() {
        var proposal = AlternativeHubs.nearestWithFreeDocks(praiaDaRibeira, freeDocks(saoBras650, 3), RADIUS);

        assertThat(proposal).hasValueSatisfying(alternative -> {
            assertThat(alternative.hub()).isEqualTo(saoBras650);
            assertThat(alternative.distanceMeters()).isEqualTo(650);
        });
    }

    @ParameterizedTest(name = "um hub a {1} m com docas livres é proposto: {2}")
    @CsvSource({
            "32.6489842, 999, true",
            "32.6489932, 1000, true",
            "32.6490022, 1001, false"
    })
    void theRadiusIncludesItsLimit(double latitude, long metres, boolean proposed) {
        Location candidate = hub("sao-bras", "São Brás", latitude);

        assertThat(praiaDaRibeira.distanceMetersTo(candidate)).isEqualTo(metres);
        assertThat(AlternativeHubs.nearestWithFreeDocks(praiaDaRibeira, freeDocks(candidate, 1), RADIUS).isPresent())
                .isEqualTo(proposed);
    }

    @Test
    void aFullHubIsNotProposed() {
        assertThat(AlternativeHubs.nearestWithFreeDocks(praiaDaRibeira, freeDocks(saoBras650, 0), RADIUS)).isEmpty();
    }

    @Test
    void aPointOfInterestIsNeverProposedBecauseItDoesNotAcceptReturns() {
        Location viewpoint = Location.pointOfInterest("miradouro", "Miradouro", 32.6458456, LONGITUDE);

        assertThat(AlternativeHubs.nearestWithFreeDocks(praiaDaRibeira, freeDocks(viewpoint, 5), RADIUS)).isEmpty();
    }

    @Test
    void theFullHubItselfIsNeverProposed() {
        Map<Location, Integer> network = new LinkedHashMap<>();
        network.put(praiaDaRibeira, 4);

        assertThat(AlternativeHubs.nearestWithFreeDocks(praiaDaRibeira, network, RADIUS)).isEmpty();
    }

    @Test
    void theNearestHubWithFreeDocksWins() {
        Location hub999 = hub("hub-999", "Hub a 999 m", 32.6489842);

        var proposal = AlternativeHubs.nearestWithFreeDocks(praiaDaRibeira, freeDocks(hub999, 2, saoBras650, 1), RADIUS);

        assertThat(proposal).hasValueSatisfying(alternative -> assertThat(alternative.hub()).isEqualTo(saoBras650));
    }

    @Test
    void aNearerFullHubDoesNotHideAFartherHubWithFreeDocks() {
        Location hub999 = hub("hub-999", "Hub a 999 m", 32.6489842);

        var proposal = AlternativeHubs.nearestWithFreeDocks(praiaDaRibeira, freeDocks(saoBras650, 0, hub999, 2), RADIUS);

        assertThat(proposal).hasValueSatisfying(alternative -> assertThat(alternative.distanceMeters()).isEqualTo(999));
    }

    @Test
    void twoHubsAtTheSameDistanceAreDecidedByCode() {
        Location east = Location.hub("b-este", "Este", LATITUDE, -16.9130, 12);
        Location west = Location.hub("a-oeste", "Oeste", LATITUDE, -16.9270, 12);

        var proposal = AlternativeHubs.nearestWithFreeDocks(praiaDaRibeira, freeDocks(east, 1, west, 1), RADIUS);

        assertThat(proposal).hasValueSatisfying(alternative -> assertThat(alternative.hub()).isEqualTo(west));
    }

    @ParameterizedTest
    @ValueSource(longs = {0, -1})
    void theRadiusMustBePositive(long radius) {
        assertThatThrownBy(() -> AlternativeHubs.nearestWithFreeDocks(praiaDaRibeira, freeDocks(), radius))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
