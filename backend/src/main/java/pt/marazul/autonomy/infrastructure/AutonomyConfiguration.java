package pt.marazul.autonomy.infrastructure;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import pt.marazul.autonomy.application.AutonomyService;
import pt.marazul.autonomy.application.DestinationPort;
import pt.marazul.autonomy.application.MarginPort;
import pt.marazul.autonomy.application.ReturnRequirementService;
import pt.marazul.autonomy.application.RouteConsumptionPort;
import pt.marazul.contract.api.ContractFacade;
import pt.marazul.network.api.NetworkApi;
import pt.marazul.network.api.NetworkLocation;

@Configuration(proxyBeanMethods = false)
class AutonomyConfiguration {
    @Bean
    RouteConsumptionPort routeConsumptionPort(NetworkApi network) {
        return network::consumptionTenthsPp;
    }

    @Bean
    MarginPort marginPort(ContractFacade contract) {
        return () -> contract.current().autonomyMarginTenthsPp();
    }

    @Bean
    AutonomyService autonomyService(RouteConsumptionPort consumption, MarginPort margin, DestinationPort destinations) {
        return new AutonomyService(consumption, margin, destinations);
    }

    @Bean
    DestinationPort destinationPort(NetworkApi network) {
        return code -> network.location(code).map(AutonomyConfiguration::destination);
    }

    @Bean
    ReturnRequirementService returnRequirementService(DestinationPort destinations, RouteConsumptionPort consumption,
                                                      MarginPort margin) {
        return new ReturnRequirementService(destinations, consumption, margin);
    }

    private static DestinationPort.Destination destination(NetworkLocation location) {
        return new DestinationPort.Destination(location.code(), location.hasHub());
    }
}
