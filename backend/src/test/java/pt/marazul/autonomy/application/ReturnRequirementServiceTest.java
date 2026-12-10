package pt.marazul.autonomy.application;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class ReturnRequirementServiceTest {
    private static final String HUB = "hotel-alvina-mar";
    private static final String BEACH = "praia-da-ribeira";
    private static final String VIEWPOINT = "miradouro-costa-norte";
    private static final int RETURN_CONSUMPTION_TENTHS = 93;

    private final Map<String, DestinationPort.Destination> places = Map.of(
            HUB, new DestinationPort.Destination(HUB, true),
            BEACH, new DestinationPort.Destination(BEACH, true),
            VIEWPOINT, new DestinationPort.Destination(VIEWPOINT, false));
    private final DestinationPort destinations = code -> Optional.ofNullable(places.get(code));
    private final RouteConsumptionPort consumption = (from, to) ->
            VIEWPOINT.equals(from) && HUB.equals(to) ? Optional.of(RETURN_CONSUMPTION_TENTHS) : Optional.empty();
    private final ListAppender<ILoggingEvent> logs = new ListAppender<>();
    private final Logger logger = (Logger) LoggerFactory.getLogger(ReturnRequirementService.class);

    @BeforeEach
    void captureLogs() {
        logs.start();
        logger.addAppender(logs);
    }

    @AfterEach
    void releaseLogs() {
        logger.detachAppender(logs);
    }

    private ReturnRequirementService service(int marginTenthsPp) {
        return new ReturnRequirementService(destinations, consumption, () -> marginTenthsPp);
    }

    @ParameterizedTest(name = "margem {0} décimas de pp: exigência de regresso {1}")
    @CsvSource({"150, 243", "0, 93", "1, 94"})
    void thePointOfInterestRequiresTheReturnConsumptionPlusTheContractMargin(int margin, int expected) {
        assertThat(service(margin).returnRequirementTenthsPp(VIEWPOINT, HUB)).contains(expected);
    }

    @Test
    void theMarginIsReadFromThePortOnEveryCall() {
        int[] margin = {150};
        ReturnRequirementService service = new ReturnRequirementService(destinations, consumption, () -> margin[0]);

        assertThat(service.returnRequirementTenthsPp(VIEWPOINT, HUB)).contains(243);
        margin[0] = 0;
        assertThat(service.returnRequirementTenthsPp(VIEWPOINT, HUB)).contains(93);
    }

    @Test
    void aDestinationWithAHubHasNoRequirementAndNoWarning() {
        assertThat(service(150).returnRequirementTenthsPp(BEACH, HUB)).isEmpty();
        assertThat(logs.list).isEmpty();
    }

    @Test
    void anUnknownDestinationHasNoRequirement() {
        assertThat(service(150).returnRequirementTenthsPp("sitio-desconhecido", HUB)).isEmpty();
        assertThat(logs.list).isEmpty();
    }

    @Test
    void aMissingReturnSegmentHasNoRequirementAndIsLoggedAsAWarningWithTheRule() {
        assertThat(service(150).returnRequirementTenthsPp(VIEWPOINT, "hub-sem-troco")).isEmpty();

        assertThat(logs.list).singleElement().satisfies(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.WARN);
            assertThat(event.getKeyValuePairs()).extracting(pair -> pair.key + "=" + pair.value)
                    .containsExactlyInAnyOrder("rule=BR4", "destination=" + VIEWPOINT, "origin=hub-sem-troco");
        });
    }
}
