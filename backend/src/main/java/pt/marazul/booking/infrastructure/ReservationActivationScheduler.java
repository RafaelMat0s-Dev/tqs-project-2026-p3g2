package pt.marazul.booking.infrastructure;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import pt.marazul.booking.application.DueReservationActivator;

import java.time.Clock;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
public class ReservationActivationScheduler {
    private final DueReservationActivator activation;
    private final Clock clock;

    public ReservationActivationScheduler(DueReservationActivator activation, Clock clock) {
        this.activation = activation;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${marazul.booking.activation-interval:30s}")
    public void activateDueReservations() {
        activation.activateDue(clock.instant());
    }
}
