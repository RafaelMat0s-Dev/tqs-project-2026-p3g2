package pt.marazul.autonomy.infrastructure;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import pt.marazul.autonomy.application.AutonomyService;
import pt.marazul.autonomy.application.MarginPort;
import pt.marazul.autonomy.application.RouteConsumptionPort;
import pt.marazul.contract.api.ContractFacade;
import pt.marazul.network.api.NetworkApi;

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
    AutonomyService autonomyService(RouteConsumptionPort consumption, MarginPort margin) {
        return new AutonomyService(consumption, margin);
    }
}
