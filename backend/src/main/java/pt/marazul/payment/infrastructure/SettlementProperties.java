package pt.marazul.payment.infrastructure;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties("marazul.payment.settlement")
record SettlementProperties(int maxAttempts, Duration retryDelay) { }
