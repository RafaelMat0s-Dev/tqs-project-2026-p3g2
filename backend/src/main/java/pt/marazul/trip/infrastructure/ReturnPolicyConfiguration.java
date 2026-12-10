package pt.marazul.trip.infrastructure;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import pt.marazul.trip.domain.ReturnPolicy;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(ReturnPolicyProperties.class)
class ReturnPolicyConfiguration {
    @Bean
    ReturnPolicy returnPolicy(ReturnPolicyProperties properties) {
        return new ReturnPolicy(properties.alternativeHubRadiusMeters(), properties.operatorContact());
    }
}
