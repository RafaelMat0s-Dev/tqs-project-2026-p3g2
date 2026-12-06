package pt.marazul.autonomy.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Optional;

public class ReturnRequirementService {
    private static final Logger log = LoggerFactory.getLogger(ReturnRequirementService.class);
    private static final String RULE = "BR4";

    private final DestinationPort destinations;
    private final RouteConsumptionPort consumption;
    private final MarginPort margin;

    public ReturnRequirementService(DestinationPort destinations, RouteConsumptionPort consumption, MarginPort margin) {
        this.destinations = destinations;
        this.consumption = consumption;
        this.margin = margin;
    }

    public Optional<Integer> returnRequirementTenthsPp(String destinationCode, String originHubCode) {
        return destinations.find(destinationCode)
                .filter(destination -> !destination.hasHub())
                .flatMap(destination -> returnConsumption(destinationCode, originHubCode))
                .map(tenths -> tenths + margin.marginTenthsPp());
    }

    private Optional<Integer> returnConsumption(String destinationCode, String originHubCode) {
        Optional<Integer> tenths = consumption.consumptionTenthsPp(destinationCode, originHubCode);
        if (tenths.isEmpty()) {
            log.atWarn()
                    .addKeyValue("rule", RULE)
                    .addKeyValue("destination", destinationCode)
                    .addKeyValue("origin", originHubCode)
                    .log("Sem troço de regresso para calcular a carga exigida");
        }
        return tenths;
    }
}
