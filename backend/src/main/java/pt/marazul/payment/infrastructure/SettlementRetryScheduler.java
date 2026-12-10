package pt.marazul.payment.infrastructure;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import pt.marazul.payment.application.TripSettlementService;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
public class SettlementRetryScheduler {
    private final TripSettlementService settlements;

    public SettlementRetryScheduler(TripSettlementService settlements) {
        this.settlements = settlements;
    }

    @Scheduled(fixedDelayString = "${marazul.payment.settlement.retry-interval:60s}")
    public void retryDueSettlements() {
        settlements.retryDue();
    }
}
