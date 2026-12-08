package pt.marazul.gbfs.domain;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class StationTest {

    @ParameterizedTest
    @CsvSource({"12, 0, 0", "12, 12, 0", "12, 3, 9"})
    void acceptsFreeDocksBetweenZeroAndTheCapacity(int capacity, int free, int vehicles) {
        assertThatCode(() -> station(capacity, free, vehicles)).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @CsvSource({"12, -1, 0", "12, 13, 0", "12, 3, -1"})
    void rejectsImpossibleCounts(int capacity, int free, int vehicles) {
        assertThatIllegalArgumentException().isThrownBy(() -> station(capacity, free, vehicles));
    }

    private static Station station(int capacity, int free, int vehicles) {
        return new Station("sao-bras", "São Brás", 32.65, -16.91, capacity, free, vehicles);
    }
}
