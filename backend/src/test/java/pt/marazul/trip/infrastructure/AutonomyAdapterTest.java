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
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class AutonomyAdapterTest {
    private final List<String> deadlineChecks = new ArrayList<>();

    private final AutonomyApi autonomy = new AutonomyApi() {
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
            deadlineChecks.add(originHubCode + ">" + destinationCode + " " + unlockAt + " " + deadline + " "
                    + speedKmh + " km/h " + zone);
        }
    };

    private final AutonomyAdapter adapter = new AutonomyAdapter(autonomy);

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

    @Test
    void theDeadlineCheckIsPassedToTheAutonomyAsItCame() {
        adapter.requireReturnBeforeDeadline("hotel-alvina-mar", "miradouro-costa-norte",
                Instant.parse("2026-07-15T16:10:00Z"), LocalTime.of(18, 0), 15, ZoneId.of("Europe/Lisbon"));

        assertThat(deadlineChecks).containsExactly(
                "hotel-alvina-mar>miradouro-costa-norte 2026-07-15T16:10:00Z 18:00 15 km/h Europe/Lisbon");
    }
}
