package pt.marazul.trip.infrastructure;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import pt.marazul.autonomy.api.AutonomyApi;
import pt.marazul.autonomy.application.Route;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class AutonomyAdapterTest {
    private static final AutonomyApi AUTONOMY = new AutonomyApi() {
        @Override
        public Optional<Route> route(String from, String to) {
            return Optional.empty();
        }

        @Override
        public Optional<Integer> requiredBatteryPercentage(String from, String to) {
            return Optional.empty();
        }

        @Override
        public Optional<Integer> returnRequirementTenthsPp(String destinationCode, String originHubCode) {
            return "miradouro-costa-norte".equals(destinationCode) ? Optional.of(243) : Optional.empty();
        }

        @Override
        public boolean returnBreached(int requirementTenthsPp, int batteryPercentage) {
            return batteryPercentage * 10 < requirementTenthsPp;
        }

        @Override
        public void requireReturnBeforeDeadline(String originHubCode, String destinationCode, Instant unlockAt,
                                                LocalTime deadline, int speedKmh, ZoneId zone) {
            // A BR5 não é usada por estes testes.
        }
    };

    private final AutonomyAdapter adapter = new AutonomyAdapter(AUTONOMY);

    @Test
    void theRequirementInTenthsBecomesAPercentagePointsDecimal() {
        assertThat(adapter.returnRequirement("miradouro-costa-norte", "hotel-alvina-mar"))
                .hasValueSatisfying(requirement -> assertThat(requirement).isEqualByComparingTo("24.3"));
    }

    @Test
    void noRequirementStaysEmpty() {
        assertThat(adapter.returnRequirement("praia-da-ribeira", "hotel-alvina-mar")).isEmpty();
    }

    @ParameterizedTest(name = "{0} % com 24,3 exigidos: violada = {1}")
    @CsvSource({"24, true", "25, false"})
    void theDecimalRequirementIsPassedToTheApiInTenths(int battery, boolean breached) {
        assertThat(adapter.isBreached(new BigDecimal("24.3"), battery)).isEqualTo(breached);
    }
}
