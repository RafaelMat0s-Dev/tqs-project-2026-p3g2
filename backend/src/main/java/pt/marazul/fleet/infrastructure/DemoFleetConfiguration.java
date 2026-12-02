package pt.marazul.fleet.infrastructure;

import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import pt.marazul.fleet.api.FleetApi;
import pt.marazul.fleet.domain.DemoFleet;

@Configuration(proxyBeanMethods = false)
@ConditionalOnBooleanProperty("marazul.demo.enabled")
@EnableConfigurationProperties(DemoFleetProperties.class)
class DemoFleetConfiguration {
    @Bean
    DemoFleetSeeder demoFleetSeeder(FleetApi fleet, DemoFleetProperties properties) {
        return new DemoFleetSeeder(fleet, DemoFleet.plan(properties.fleetSize(), properties.hubs()));
    }
}
