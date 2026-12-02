package pt.marazul.identity.api;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import pt.marazul.shared.infrastructure.ClockConfiguration;

import java.time.Clock;

@TestConfiguration(proxyBeanMethods = false)
class FixedClockConfiguration {
    @Bean
    @Primary
    Clock fixedClock() {
        return Clock.fixed(StaysTestSupport.NOW, ClockConfiguration.OPERATING_ZONE);
    }
}
