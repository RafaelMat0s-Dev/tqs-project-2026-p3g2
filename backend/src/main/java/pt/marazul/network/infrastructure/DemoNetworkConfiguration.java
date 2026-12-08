package pt.marazul.network.infrastructure;

import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import pt.marazul.network.application.SegmentService;

@Configuration(proxyBeanMethods = false)
@ConditionalOnBooleanProperty("marazul.demo.enabled")
class DemoNetworkConfiguration {
    @Bean
    DemoNetworkSeeder demoNetworkSeeder(SegmentService segments) {
        return new DemoNetworkSeeder(segments);
    }
}
