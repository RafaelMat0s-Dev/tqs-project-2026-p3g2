package pt.marazul.autonomy.api;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import pt.marazul.autonomy.application.AutonomyService;
import pt.marazul.autonomy.application.DestinationPort;
import pt.marazul.autonomy.application.ReturnDeadlineService;
import pt.marazul.autonomy.application.ReturnRequirementService;
import pt.marazul.shared.domain.BusinessRuleViolation;

import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ServiceAutonomyApiTest {
    private static final String HUB = "hotel-alvina-mar";
    private static final String VIEWPOINT = "miradouro-costa-norte";

    private final AutonomyApi api = new ServiceAutonomyApi(
            new AutonomyService((from, to) -> Optional.empty(), () -> 150, code -> Optional.empty()),
            new ReturnRequirementService(code -> Optional.of(new DestinationPort.Destination(code, false)),
                    (from, to) -> Optional.of(93), () -> 150),
            new ReturnDeadlineService(code -> Optional.of(new DestinationPort.Destination(code, false)),
                    (from, to) -> Optional.of(6200)));

    @Test
    void theReturnDeadlineOfBr5IsCheckedForAPointOfInterest() {
        ZoneId lisbon = ZoneId.of("Europe/Lisbon");
        LocalTime sixPm = LocalTime.of(18, 0);

        assertThatCode(() -> api.requireReturnBeforeDeadline(HUB, VIEWPOINT, Instant.parse("2026-12-10T17:10:00Z"),
                sixPm, 15, lisbon)).doesNotThrowAnyException();
        assertThatThrownBy(() -> api.requireReturnBeforeDeadline(HUB, VIEWPOINT,
                Instant.parse("2026-12-10T17:11:00Z"), sixPm, 15, lisbon))
                .isInstanceOfSatisfying(BusinessRuleViolation.class, e -> assertThat(e.rule()).isEqualTo("BR5"));
    }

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
