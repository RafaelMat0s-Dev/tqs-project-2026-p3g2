package pt.marazul.payment.infrastructure;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import pt.marazul.payment.domain.SettlementPolicy;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(SettlementProperties.class)
class SettlementConfiguration {
    @Bean
    SettlementPolicy settlementPolicy(SettlementProperties properties) {
        return new SettlementPolicy(properties.maxAttempts(), properties.retryDelay());
    }
}
