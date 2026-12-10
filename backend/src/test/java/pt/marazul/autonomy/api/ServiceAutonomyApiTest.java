package pt.marazul.autonomy.api;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import pt.marazul.autonomy.application.AutonomyService;
import pt.marazul.autonomy.application.DestinationPort;
import pt.marazul.autonomy.application.ReturnRequirementService;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class ServiceAutonomyApiTest {
    private static final String HUB = "hotel-alvina-mar";
    private static final String VIEWPOINT = "miradouro-costa-norte";

    private final AutonomyApi api = new ServiceAutonomyApi(
            new AutonomyService((from, to) -> Optional.empty(), () -> 150, code -> Optional.empty()),
            new ReturnRequirementService(code -> Optional.of(new DestinationPort.Destination(code, false)),
                    (from, to) -> Optional.of(93), () -> 150));

    @Test
    void theReturnRequirementIsTheReturnConsumptionPlusTheMargin() {
        assertThat(api.returnRequirementTenthsPp(VIEWPOINT, HUB)).contains(243);
    }

    @ParameterizedTest(name = "{0} % com exigência {1}: violada = {2}")
    @CsvSource({"24, 243, true", "25, 243, false", "14, 150, true", "15, 150, false", "9, 93, true", "10, 93, false"})
    void theReturnIsBreachedWhenTheChargeIsBelowTheRequirement(int battery, int requirement, boolean breached) {
        assertThat(api.returnBreached(requirement, battery)).isEqualTo(breached);
    }
}
