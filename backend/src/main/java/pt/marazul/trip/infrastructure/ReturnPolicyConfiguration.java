package pt.marazul.trip.infrastructure;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import pt.marazul.trip.domain.ReturnPolicy;

/** Lê o raio do hub alternativo e o contacto do operador de {@code marazul.trip.returns.*}. */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(ReturnPolicyProperties.class)
class ReturnPolicyConfiguration {
    @Bean
    ReturnPolicy returnPolicy(ReturnPolicyProperties properties) {
        return new ReturnPolicy(properties.alternativeHubRadiusMeters(), properties.operatorContact());
    }
}
